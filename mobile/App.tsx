import React,{useEffect,useState} from "react";
import {ActivityIndicator,Alert,ScrollView,StyleSheet,View,Pressable,Platform} from "react-native";
import {SafeAreaProvider,SafeAreaView} from "react-native-safe-area-context";
import AsyncStorage from "@react-native-async-storage/async-storage";
import * as SecureStore from "expo-secure-store";

import {StatusBar} from "expo-status-bar";
import {Ionicons} from "@expo/vector-icons";
import ReferenceBankingUI from "./ReferenceBankingUI";
import EpayLogo from "./EpayLogo";
import {Text,TextInput} from "./Typography";
import {useFonts} from "@expo-google-fonts/google-sans-flex/useFonts";
import {GoogleSansFlex_400Regular} from "@expo-google-fonts/google-sans-flex/400Regular";
import {GoogleSansFlex_500Medium} from "@expo-google-fonts/google-sans-flex/500Medium";
import {GoogleSansFlex_600SemiBold} from "@expo-google-fonts/google-sans-flex/600SemiBold";
import {GoogleSansFlex_700Bold} from "@expo-google-fonts/google-sans-flex/700Bold";
import {GoogleSansFlex_800ExtraBold} from "@expo-google-fonts/google-sans-flex/800ExtraBold";
import {GoogleSansFlex_900Black} from "@expo-google-fonts/google-sans-flex/900Black";

import Constants from "expo-constants";
function resolveApiBase(){
 const configured=process.env.EXPO_PUBLIC_API_BASE_URL?.trim();
 if(configured)return configured.replace(/\/+$/,"");

 // Physical Expo Go devices must reach the development machine over LAN.
 // Expo SDK versions expose the debugger host through slightly different
 // config locations, so support both forms before falling back to emulator
 // and localhost addresses.
 const hostUri=Constants.expoConfig?.hostUri;
 const debuggerHost=(Constants as any).expoGoConfig?.debuggerHost;
 const rawHost=hostUri||debuggerHost;
 const host=rawHost?.split(":")[0];

 if(host&&host!=="localhost"&&host!=="127.0.0.1"){
   return "http://"+host+":8090";
 }

 return Platform.OS==="android"?"http://10.0.2.2:8090":"http://localhost:8090";
}
const API=resolveApiBase();
const key=()=> "mobile-"+Date.now()+"-"+Math.random().toString(36).slice(2,12);

async function api(path:string,init:RequestInit={},token?:string){
 const h=new Headers(init.headers);
 h.set("Content-Type","application/json");
 if(token)h.set("Authorization","Bearer "+token);
 const r=await fetch(API+path,{...init,headers:h});
 const raw=await r.text();
 let b:any={};
 try{b=raw?JSON.parse(raw):{}}catch{}
 if(!r.ok){const err:any=new Error(b.error||b.message||"Request failed ("+r.status+")");err.status=r.status;throw err}
 return b;
}

type Auth={token:string;refreshToken:string;userNumber:string};
type Wallet={walletNumber:string;currencyCode:string;ledgerBalance:number;availableBalance:number;status:string};
type Customer={firstName:string;lastName:string;customerNumber:string};
type Entry={transactionNumber:string;transactionType:string;status:string;direction:string;amount:number;currencyCode:string;reference:string;description:string;createdAt:string};
type Statement={entries:Entry[]};
type Beneficiary={id:string;walletNumber:string;nickname:string;status:string};
type Transfer={paymentNumber:string;transactionNumber:string;status:string;currencyCode:string;amount:number};
type PaymentDetail={paymentNumber:string;transactionNumber:string;status:string;channel:string;paymentMethod:string;payerType:string;payeeType:string;amount:number;feeAmount:number;taxAmount:number;totalAmount:number;currencyCode:string;reference:string;description:string;createdAt:string;completedAt:string};

export default function App(){
 const [fontsLoaded,fontError]=useFonts({GoogleSansFlex_400Regular,GoogleSansFlex_500Medium,GoogleSansFlex_600SemiBold,GoogleSansFlex_700Bold,GoogleSansFlex_800ExtraBold,GoogleSansFlex_900Black});
 const [auth,setAuth]=useState<Auth|null>(null);
 const [wallet,setWallet]=useState<Wallet|null>(null);
 const [customer,setCustomer]=useState<Customer|null>(null);
 const [entries,setEntries]=useState<Entry[]>([]);
 const [beneficiaries,setBeneficiaries]=useState<Beneficiary[]>([]);
 const [loading,setLoading]=useState(true);
 const [splash,setSplash]=useState(true);
 const [mode,setMode]=useState<"login"|"register">("login");
 const [busy,setBusy]=useState(false);
 const [user,setUser]=useState("");
 const [password,setPassword]=useState("");
 const [first,setFirst]=useState("");
 const [last,setLast]=useState("");
 const [phone,setPhone]=useState("");
 const [otpChallenge,setOtpChallenge]=useState<string|null>(null);
 const [otpCode,setOtpCode]=useState("");
 const [registeredEpayNumber,setRegisteredEpayNumber]=useState<string|null>(null);

 useEffect(()=>{
  let mounted=true;
  SecureStore.getItemAsync("epay.auth").then(async v=>{if(!mounted)return;if(v){try{const a=JSON.parse(v) as Auth;setAuth(a);authRef.current=a;await refresh(a)}catch{await SecureStore.deleteItemAsync("epay.auth");setAuth(null);authRef.current=null}}setLoading(false)});
  const timer=setTimeout(()=>setSplash(false),1100);
  return()=>{mounted=false;clearTimeout(timer)};
 },[]);
 const authRef=React.useRef<Auth|null>(null);
 const refreshPromiseRef=React.useRef<Promise<Auth>|null>(null);

 useEffect(()=>{authRef.current=auth},[auth]);

 let refreshPromise:Promise<Auth>|null=refreshPromiseRef.current;

 async function persistAuth(a:Auth){
  await SecureStore.setItemAsync("epay.auth",JSON.stringify(a));
  setAuth(a);
 }

 async function refreshSession(current:Auth):Promise<Auth>{
  if(refreshPromiseRef.current)return refreshPromiseRef.current;
  refreshPromiseRef.current=(async()=>{
   try{
    const next=await api("/api/v1/auth/refresh",{method:"POST",body:JSON.stringify({refreshToken:current.refreshToken})});
    const a={token:next.token,refreshToken:next.refreshToken,userNumber:next.userNumber};
    await SecureStore.setItemAsync("epay.auth",JSON.stringify(a));
    setAuth(a);
    return a;
   }finally{
    refreshPromise=null;
   }
  })();
  return refreshPromise;
 }

 async function authApi(path:string,init:RequestInit={},current=authRef.current){
  if(!current)throw new Error("NOT_AUTHENTICATED");
  try{
   return await api(path,init,current.token);
  }catch(e:any){
   if(e.status!==401&&e.status!==403)throw e;
   try{
    const next=await refreshSession(current);
    return await api(path,init,next.token);
   }catch(refreshError){
    await SecureStore.deleteItemAsync("epay.auth");
    setAuth(null);
    setWallet(null);
    setEntries([]);
    setBeneficiaries([]);
    setCustomer(null);
    throw new Error("SESSION_EXPIRED");
   }
  }
 }

 async function refresh(current:Auth|null=authRef.current){
  if(!current)return;
  try{
   const w=await authApi("/api/v1/wallets/me",{},current);
   const s=await authApi("/api/v1/wallets/me/statement",{},current);
   const b=await authApi("/api/v1/beneficiaries",{},current);
   const cust=await authApi("/api/v1/customers/me",{},current);
   setWallet(w);
   setEntries((s as Statement).entries||[]);
   setBeneficiaries((b as Beneficiary[])||[]);
   setCustomer(cust as Customer);
  }catch(e:any){
   if(e.message!=="SESSION_EXPIRED")Alert.alert("e-Pay",e.message);
  }
 }
 async function login(){
  try{
   setBusy(true);
   let deviceId=await AsyncStorage.getItem("epay.device.id");
   if(!deviceId){deviceId="dev-"+Date.now()+"-"+Math.random().toString(36).slice(2,14);await AsyncStorage.setItem("epay.device.id",deviceId)}
   const r=await api("/api/v1/auth/login",{method:"POST",body:JSON.stringify({userNumber:user,password,deviceIdentifier:deviceId,deviceFingerprint:"mobile-installation",platform:Platform.OS,model:"unknown",osVersion:"unknown",appVersion:"0.1.0"})});
   if(r.otpRequired){setOtpChallenge(r.challengeId);Alert.alert("Verify this device","We sent a verification code to your registered mobile number.");return}
   const a={token:r.token,refreshToken:r.refreshToken,userNumber:r.userNumber};
   await SecureStore.setItemAsync("epay.auth",JSON.stringify(a));
   setAuth(a);
   await refresh(a);
  }catch(e:any){Alert.alert("Sign in failed",e.message)}finally{setBusy(false)}
 }

 async function verifyDevice(){
  try{
   setBusy(true);
   const deviceId=await AsyncStorage.getItem("epay.device.id");
   if(!deviceId||!otpChallenge)throw new Error("DEVICE_VERIFICATION_EXPIRED");
   const r=await api("/api/v1/auth/device/verify",{method:"POST",body:JSON.stringify({userNumber:user,challengeId:otpChallenge,code:otpCode,deviceIdentifier:deviceId,deviceFingerprint:"mobile-installation",platform:Platform.OS,model:"unknown",osVersion:"unknown",appVersion:"0.1.0"})});
   const a={token:r.token,refreshToken:r.refreshToken,userNumber:r.userNumber};
   await SecureStore.setItemAsync("epay.auth",JSON.stringify(a));
   setOtpChallenge(null);setOtpCode("");setAuth(a);
   await refresh(a);
  }catch(e:any){Alert.alert("Verification failed",e.message)}finally{setBusy(false)}
 }

 async function register(){
  try{
   setBusy(true);
   const r=await api("/api/v1/auth/register",{method:"POST",body:JSON.stringify({firstName:first,middleName:"",lastName:last,password,nationality:"Zimbabwean",countryOfResidence:"Zimbabwe",phoneNumber:phone})});
   setRegisteredEpayNumber(r.userNumber);
  }catch(e:any){Alert.alert("Registration failed",e.message)}finally{setBusy(false)}
 }

 async function send(recipient:string,amount:number,reference:string,pin:string):Promise<Transfer|null>{
  if(!auth)return null;
  try{
   setBusy(true);
   const r=await authApi("/api/v1/transfers",{method:"POST",headers:{"Idempotency-Key":key(),"X-Transaction-PIN":pin},body:JSON.stringify({recipientWalletNumber:recipient,amount,currencyCode:"USD",reference:reference||"Personal transfer"})});
   await refresh();
   return r as Transfer;
  }catch(e:any){Alert.alert("Payment failed",e.message);return null}finally{setBusy(false)}
 }

 async function fund(amount:number){
  if(!auth)return false;
  try{
   setBusy(true);
   await authApi("/api/v1/sandbox/funding",{method:"POST",headers:{"Idempotency-Key":key()},body:JSON.stringify({amount,currencyCode:"USD",reference:"Mobile sandbox funding"})});
   await refresh();return true;
  }catch(e:any){Alert.alert("Funding failed",e.message);return false}finally{setBusy(false)}
 }

 async function setPin(pin:string){
  if(!auth)return false;
  try{
   setBusy(true);
   await authApi("/api/v1/security/transaction-pin",{method:"POST",body:JSON.stringify({pin})});
   return true;
  }catch(e:any){Alert.alert("PIN setup failed",e.message);return false}finally{setBusy(false)}
 }

 async function addBeneficiary(walletNumber:string,nickname:string,pin:string){
  if(!auth)return false;
  try{
   setBusy(true);
   await authApi("/api/v1/beneficiaries",{method:"POST",headers:{"X-Transaction-PIN":pin},body:JSON.stringify({walletNumber,nickname})});
   await refresh();return true;
  }catch(e:any){Alert.alert("Beneficiary not added",e.message);return false}finally{setBusy(false)}
 }

 async function removeBeneficiary(id:string,pin:string){
  if(!auth)return false;
  try{
   setBusy(true);
   await authApi("/api/v1/beneficiaries/"+encodeURIComponent(id),{method:"DELETE",headers:{"X-Transaction-PIN":pin}});
   await refresh();return true;
  }catch(e:any){Alert.alert("Beneficiary removal failed",e.message);return false}finally{setBusy(false)}
 }

 async function paymentDetail(paymentNumber:string):Promise<PaymentDetail|null>{
  if(!auth)return null;
  try{return await authApi("/api/v1/payments/"+encodeURIComponent(paymentNumber)) as PaymentDetail}
  catch(e:any){Alert.alert("Payment details",e.message);return null}
 }

 async function logout(){
  if(auth){try{await api("/api/v1/auth/logout",{method:"POST"},auth.token)}catch{}}
  await SecureStore.deleteItemAsync("epay.auth");
  setAuth(null);setWallet(null);setEntries([]);setBeneficiaries([]);
 }

 if((!fontsLoaded&&!fontError)||loading||splash)return <Splash/>;
 if(!auth)return <SafeAreaProvider><Auth mode={mode} registeredEpayNumber={registeredEpayNumber} onDismissRegistration={()=>setRegisteredEpayNumber(null)} busy={busy} user={user} password={password} first={first} last={last} phone={phone} otpChallenge={otpChallenge} otpCode={otpCode} setOtpCode={setOtpCode} setUser={setUser} setPassword={setPassword} setFirst={setFirst} setLast={setLast} onLogin={login} onVerifyDevice={verifyDevice} onRegister={register} setPhone={setPhone} onMode={setMode}/></SafeAreaProvider>;

 return <SafeAreaProvider><SafeAreaView style={x.app}>
  <StatusBar style="dark"/>
  <ReferenceBankingUI
   customer={customer}
   wallet={wallet}
   entries={entries}
   beneficiaries={beneficiaries}
   busy={busy}
   onSendMoney={send}
   onFundMoney={fund}
   onSetPin={setPin}
   onLogout={logout}
   onAddBeneficiary={addBeneficiary}
   onRemoveBeneficiary={removeBeneficiary}
   onPaymentDetail={paymentDetail}
  />
 </SafeAreaView></SafeAreaProvider>;
}

function Splash(){
 return <SafeAreaProvider><SafeAreaView style={x.splash}>
  <StatusBar style="dark"/>
  <View pointerEvents="none" style={x.splashArcOne}/>
  <View pointerEvents="none" style={x.splashArcTwo}/>
  <View pointerEvents="none" style={x.splashArcThree}/>
  <EpayLogo width={300} height={120}/>
  <Text style={x.splashTagline}>Send. Receive. Pay. Grow.</Text>
  <View style={x.splashBottom}>
   <View style={x.loaderRing}><View style={x.loaderGap}/></View>
   <Text style={x.splashLoading}>Getting things ready...</Text>
  </View>
 </SafeAreaView></SafeAreaProvider>
}

function Auth({mode,busy,user,password,first,last,phone,otpChallenge,otpCode,registeredEpayNumber,setOtpCode,setUser,setPassword,setFirst,setLast,setPhone,onLogin,onVerifyDevice,onRegister,onMode,onDismissRegistration}:{mode:"login"|"register";busy:boolean;user:string;password:string;first:string;last:string;phone:string;otpChallenge:string|null;otpCode:string;registeredEpayNumber:string|null;setOtpCode:(v:string)=>void;setUser:(v:string)=>void;setPassword:(v:string)=>void;setFirst:(v:string)=>void;setLast:(v:string)=>void;setPhone:(v:string)=>void;onLogin:()=>void;onVerifyDevice:()=>void;onRegister:()=>void;onMode:(v:"login"|"register")=>void;onDismissRegistration:()=>void}){
 const [showPassword,setShowPassword]=useState(false);
 const inputIcon=mode==="login"?"card-outline":"person-outline";
 return <SafeAreaView style={x.auth}>
  <StatusBar style="dark"/>
  <ScrollView showsVerticalScrollIndicator={false} keyboardShouldPersistTaps="handled" contentContainerStyle={x.authBody}>
   <View pointerEvents="none" style={x.authDecorOne}/>
   <View pointerEvents="none" style={x.authDecorTwo}/>
   <View pointerEvents="none" style={x.authDecorThree}/>
   <EpayLogo width={250} height={104} style={x.authLogo}/>
   <Text style={x.authTitle}>{otpChallenge?"Verify your device":mode==="login"?"Welcome back":"Create your account"}</Text>
   <Text style={x.authSub}>{otpChallenge?"Enter the 6-digit code sent to your registered mobile number.":mode==="login"?"Sign in to your account":"Open your e-Pay wallet. Your e-Pay number is created automatically."}</Text>

   {registeredEpayNumber&&mode==="register"&&<View style={x.registrationCard}>
    <Text style={x.registrationEyebrow}>ACCOUNT CREATED</Text>
    <Text style={x.registrationTitle}>Your e-pay number</Text>
    <Text style={x.registrationNumber}>{registeredEpayNumber}</Text>
    <Text style={x.registrationHint}>Save this number. You will use it to sign in to your e-Pay wallet.</Text>
    <Pressable style={x.button} onPress={()=>{setUser(registeredEpayNumber);onDismissRegistration();onMode("login")}}>
     <Text style={x.buttonText}>Continue to sign in</Text>
    </Pressable>
   </View>}

   {otpChallenge?<View style={x.formArea}>
    <Field icon="keypad-outline" label="Verification code" value={otpCode} onChange={setOtpCode} placeholder="123456" keyboardType="number-pad" maxLength={6}/>
    <Pressable style={x.button} onPress={onVerifyDevice} disabled={busy}>{busy?<ActivityIndicator color="#fff"/>:<Text style={x.buttonText}>Verify device</Text>}</Pressable>
    <Pressable style={x.link} onPress={onLogin}><Text style={x.linkText}>Send another code</Text></Pressable>
   </View>:registeredEpayNumber&&mode==="register"?null:<View style={x.formArea}>
    {mode==="register"&&<>
      <Field icon="person-outline" label="First name" value={first} onChange={setFirst} placeholder="First name"/>
      <Field icon="person-outline" label="Last name" value={last} onChange={setLast} placeholder="Last name"/>
      <Field icon="call-outline" label="Mobile number" value={phone} onChange={setPhone} placeholder="+263 7..." keyboardType="phone-pad"/>
    </>}
    {mode==="login"&&<Field icon={inputIcon} label="e-Pay number" value={user} onChange={setUser} placeholder="EPY-..." keyboardType="default"/>}
    <Field icon="lock-closed-outline" label="Password" value={password} onChange={setPassword} placeholder="Password" secure={!showPassword} trailing onTrailing={()=>setShowPassword(v=>!v)}/>
    {mode==="login"&&<Pressable style={x.forgot}><Text style={x.forgotText}>Forgot password?</Text></Pressable>}
    <Pressable style={x.button} onPress={mode==="login"?onLogin:onRegister} disabled={busy}>{busy?<ActivityIndicator color="#fff"/>:<Text style={x.buttonText}>{mode==="login"?"Sign in":"Create account"}</Text>}</Pressable>
    {mode==="login"&&<>
      <View style={x.orRow}><View style={x.orLine}/><Text style={x.orText}>OR CONTINUE WITH</Text><View style={x.orLine}/></View>
      <View style={x.socialRow}>
       <Pressable style={x.socialButton}><Ionicons name="logo-google" size={18} color="#4285F4"/><Text style={x.socialText}>Google</Text></Pressable>
       <Pressable style={x.socialButton}><Ionicons name="logo-apple" size={18} color="#111827"/><Text style={x.socialText}>Apple</Text></Pressable>
      </View>
    </>}
   </View>}

   <Pressable style={x.link} onPress={()=>onMode(mode==="login"?"register":"login")}>
    <Text style={x.footerPrompt}>{mode==="login"?"Don't have an account? ":"Already have an account? "}<Text style={x.linkText}>{mode==="login"?"Create account":"Sign in"}</Text></Text>
   </Pressable>
   <Text style={x.sandbox}>SANDBOX · NO REAL MONEY MOVEMENT</Text>
  </ScrollView>
 </SafeAreaView>
}
function Field({label,value,onChange,placeholder,secure,icon,trailing,onTrailing,keyboardType,maxLength}:{label:string;value:string;onChange:(v:string)=>void;placeholder?:string;secure?:boolean;icon?:any;trailing?:boolean;onTrailing?:()=>void;keyboardType?:any;maxLength?:number}){
 return <View style={x.field}>
  <Text style={x.label}>{label}</Text>
  <View style={x.inputWrap}>
   {icon&&<Ionicons name={icon} size={20} color="#667A93" style={x.inputIcon}/>}
   <TextInput style={[x.input,icon&&x.inputWithIcon]} value={value} onChangeText={onChange} placeholder={placeholder} placeholderTextColor="#98A6B8" secureTextEntry={secure} autoCapitalize="none" keyboardType={keyboardType} maxLength={maxLength}/>
   {trailing&&<Pressable style={x.trailing} onPress={onTrailing}><Ionicons name={secure?"eye-outline":"eye-off-outline"} size={20} color="#667A93"/></Pressable>}
  </View>
 </View>
}
const x=StyleSheet.create({
 app:{flex:1,backgroundColor:"#F5F8FC"},loading:{flex:1,backgroundColor:"#F5F8FC",alignItems:"center",justifyContent:"center"},
 auth:{flex:1,backgroundColor:"#FFFFFF"},authBody:{minHeight:"100%",paddingHorizontal:26,paddingTop:28,paddingBottom:28},
 authLogo:{alignSelf:"center",marginTop:8,marginBottom:28},authDecorOne:{position:"absolute",width:220,height:220,borderRadius:110,borderWidth:34,borderColor:"#F0F5FD",left:-140,top:10},authDecorTwo:{position:"absolute",width:250,height:250,borderRadius:125,borderWidth:38,borderColor:"#F2F6FC",right:-160,bottom:-105},authDecorThree:{position:"absolute",width:140,height:140,borderRadius:70,borderWidth:24,borderColor:"#F5F8FD",left:-90,bottom:95},
 authTitle:{fontSize:29,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#17346E",marginTop:2},authSub:{fontSize:15,fontFamily:"GoogleSansFlex_400Regular",color:"#7D8EA8",marginTop:7,marginBottom:24},formArea:{width:"100%"},
 field:{marginBottom:15},label:{position:"absolute",width:1,height:1,opacity:0},inputWrap:{height:52,borderWidth:1,borderColor:"#D9E3F0",borderRadius:13,backgroundColor:"#FFFFFF",flexDirection:"row",alignItems:"center"},inputIcon:{marginLeft:14},input:{flex:1,height:50,paddingHorizontal:12,fontSize:14,fontFamily:"GoogleSansFlex_400Regular",color:"#172C49"},inputWithIcon:{paddingLeft:5},trailing:{width:46,height:50,alignItems:"center",justifyContent:"center"},forgot:{alignSelf:"flex-end",marginTop:-3,marginBottom:8},forgotText:{fontSize:12,fontFamily:"GoogleSansFlex_600SemiBold",fontWeight:"600",color:"#0B63E8"},
 button:{height:51,borderRadius:12,backgroundColor:"#0B4CCB",alignItems:"center",justifyContent:"center",marginTop:6},buttonText:{fontSize:14,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#FFFFFF"},
 orRow:{flexDirection:"row",alignItems:"center",marginVertical:22},orLine:{flex:1,height:1,backgroundColor:"#E2E8F0"},orText:{fontSize:9,fontFamily:"GoogleSansFlex_500Medium",fontWeight:"500",color:"#7E8DA2",marginHorizontal:10},socialRow:{flexDirection:"row",gap:12},socialButton:{flex:1,height:48,borderWidth:1,borderColor:"#DCE4EF",borderRadius:12,backgroundColor:"#FFFFFF",flexDirection:"row",alignItems:"center",justifyContent:"center",gap:9},socialText:{fontSize:12,fontFamily:"GoogleSansFlex_500Medium",fontWeight:"500",color:"#27364A"},
 link:{alignItems:"center",paddingVertical:16},linkText:{fontSize:12,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#0B63E8"},footerPrompt:{fontSize:12,fontFamily:"GoogleSansFlex_400Regular",color:"#172033"},sandbox:{textAlign:"center",fontSize:8,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",letterSpacing:1.1,color:"#9AA8BA",marginTop:5},
 registrationCard:{backgroundColor:"#F9FBFF",borderWidth:1,borderColor:"#D9E3F0",borderRadius:20,padding:20,marginBottom:12},registrationEyebrow:{fontSize:9,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",letterSpacing:1.2,color:"#3E765D"},registrationTitle:{fontSize:18,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#1E2C42",marginTop:7},registrationNumber:{fontSize:28,fontFamily:"GoogleSansFlex_900Black",fontWeight:"900",color:"#123B86",letterSpacing:.5,marginTop:9},registrationHint:{fontSize:10,fontFamily:"GoogleSansFlex_400Regular",color:"#7B8790",lineHeight:16,marginTop:8,marginBottom:10}
});
