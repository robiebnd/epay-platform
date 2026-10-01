import React,{useEffect,useState} from "react";
import {ActivityIndicator,Alert,ScrollView,StyleSheet,View,Pressable} from "react-native";
import {SafeAreaProvider,SafeAreaView} from "react-native-safe-area-context";
import AsyncStorage from "@react-native-async-storage/async-storage";
import * as SecureStore from "expo-secure-store";
import {Platform} from "react-native";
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

const API=process.env.EXPO_PUBLIC_API_BASE_URL||"http://10.0.2.2:8090";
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
type Entry={transactionNumber:string;transactionType:string;status:string;direction:string;amount:number;currencyCode:string;reference:string;description:string;createdAt:string};
type Statement={entries:Entry[]};
type Beneficiary={id:string;walletNumber:string;nickname:string;status:string};
type Transfer={paymentNumber:string;transactionNumber:string;status:string;currencyCode:string;amount:number};
type PaymentDetail={paymentNumber:string;transactionNumber:string;status:string;channel:string;paymentMethod:string;payerType:string;payeeType:string;amount:number;feeAmount:number;taxAmount:number;totalAmount:number;currencyCode:string;reference:string;description:string;createdAt:string;completedAt:string};

export default function App(){
 const [fontsLoaded,fontError]=useFonts({GoogleSansFlex_400Regular,GoogleSansFlex_500Medium,GoogleSansFlex_600SemiBold,GoogleSansFlex_700Bold,GoogleSansFlex_800ExtraBold,GoogleSansFlex_900Black});
 const [auth,setAuth]=useState<Auth|null>(null);
 const [wallet,setWallet]=useState<Wallet|null>(null);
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
  SecureStore.getItemAsync("epay.auth").then(v=>{if(!mounted)return;if(v){try{setAuth(JSON.parse(v))}catch{SecureStore.deleteItemAsync("epay.auth")}}setLoading(false)});
  const timer=setTimeout(()=>setSplash(false),1100);
  return()=>{mounted=false;clearTimeout(timer)};
 },[]);
 useEffect(()=>{if(auth)refresh()},[auth]);

 async function authApi(path:string,init:RequestInit={},current=auth){
  if(!current)throw new Error("NOT_AUTHENTICATED");
  try{return await api(path,init,current.token)}
  catch(e:any){
   if(e.status!==401)throw e;
   const next=await api("/api/v1/auth/refresh",{method:"POST",body:JSON.stringify({refreshToken:current.refreshToken})});
   const a={token:next.token,refreshToken:next.refreshToken,userNumber:next.userNumber};
   await SecureStore.setItemAsync("epay.auth",JSON.stringify(a));
   setAuth(a);
   return api(path,init,a.token);
  }
 }

 async function refresh(){
  if(!auth)return;
  try{
   const [w,s,b]=await Promise.all([
    authApi("/api/v1/wallets/me"),
    authApi("/api/v1/wallets/me/statement"),
    authApi("/api/v1/beneficiaries")
   ]);
   setWallet(w);
   setEntries((s as Statement).entries||[]);
   setBeneficiaries((b as Beneficiary[])||[]);
  }catch(e:any){Alert.alert("e-Pay",e.message)}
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
 const isRegister=mode==="register";
 return <SafeAreaView style={x.auth}>
  <StatusBar style="dark"/>
  <ScrollView showsVerticalScrollIndicator={false} contentContainerStyle={x.authBody} keyboardShouldPersistTaps="handled">
   <View pointerEvents="none" style={x.authDecorOne}/><View pointerEvents="none" style={x.authDecorTwo}/><View pointerEvents="none" style={x.authDecorThree}/>
   <EpayLogo width={270} height={105} style={x.authLogo}/>
   <Text style={x.authTitle}>{otpChallenge?"Verify your device":isRegister?"Create your account":"Welcome back"}</Text>
   <Text style={x.authSub}>{otpChallenge?"Enter the 6-digit code sent to your registered mobile number.":isRegister?"Open your e-Pay wallet. Your e-Pay number is created automatically.":"Sign in to your account"}</Text>

   {otpChallenge ? <>
    <AuthField label="Verification code" icon="shield-checkmark-outline" value={otpCode} onChange={setOtpCode} placeholder="123456" keyboardType="number-pad" maxLength={6}/>
    <Pressable style={x.button} onPress={onVerifyDevice} disabled={busy}>{busy?<ActivityIndicator color="#fff"/>:<Text style={x.buttonText}>Verify device</Text>}</Pressable>
    <Pressable style={x.link} onPress={onLogin}><Text style={x.linkText}>Send another code</Text></Pressable>
   </> : registeredEpayNumber&&isRegister ? <>
    <View style={x.registrationCard}>
     <Text style={x.registrationEyebrow}>ACCOUNT CREATED</Text>
     <Text style={x.registrationTitle}>Your e-pay number</Text>
     <Text style={x.registrationNumber}>{registeredEpayNumber}</Text>
     <Text style={x.registrationHint}>Save this number. You will use it to sign in to your e-Pay wallet.</Text>
     <Pressable style={x.button} onPress={()=>{setUser(registeredEpayNumber);onDismissRegistration();onMode("login")}}>
      <Text style={x.buttonText}>Continue to sign in</Text>
     </Pressable>
    </View>
   </> : <>
    {isRegister&&<>
     <AuthField label="First name" icon="person-outline" value={first} onChange={setFirst} placeholder="First name"/>
     <AuthField label="Last name" icon="person-outline" value={last} onChange={setLast} placeholder="Last name"/>
     <AuthField label="Mobile number" icon="phone-portrait-outline" value={phone} onChange={setPhone} placeholder="+263 7..." keyboardType="phone-pad"/>
    </>}
    {!isRegister&&<AuthField label="e-Pay number" icon="card-outline" value={user} onChange={setUser} placeholder="EPY-..."/>}
    <AuthField label="Password" icon="lock-closed-outline" value={password} onChange={setPassword} placeholder="Password" secure={!showPassword} rightIcon={showPassword?"eye-off-outline":"eye-outline"} onRightPress={()=>setShowPassword(v=>!v)}/>
    {!isRegister&&<Pressable style={x.forgot} onPress={()=>Alert.alert("Password reset","Password recovery will be connected to the secure account-recovery flow.")}><Text style={x.forgotText}>Forgot password?</Text></Pressable>}
    <Pressable style={x.button} onPress={isRegister?onRegister:onLogin} disabled={busy}>{busy?<ActivityIndicator color="#fff"/>:<Text style={x.buttonText}>{isRegister?"Create account":"Sign in"}</Text>}</Pressable>
    {!isRegister&&<>
     <View style={x.orRow}><View style={x.orLine}/><Text style={x.orText}>OR CONTINUE WITH</Text><View style={x.orLine}/></View>
     <View style={x.socialRow}>
      <Pressable style={x.socialButton} onPress={()=>Alert.alert("Google sign-in","Google authentication will be connected to the identity provider.")}><Text style={x.googleG}>G</Text><Text style={x.socialText}>Google</Text></Pressable>
      <Pressable style={x.socialButton} onPress={()=>Alert.alert("Apple sign-in","Apple authentication will be connected to the identity provider.")}><Ionicons name="logo-apple" size={18} color="#111827"/><Text style={x.socialText}>Apple</Text></Pressable>
     </View>
    </>}
   </>}
   <Pressable style={x.link} onPress={()=>onMode(mode==="login"?"register":"login")}><Text style={x.linkText}>{mode==="login"?"Don't have an account? Create account":"Back to sign in"}</Text></Pressable>
   <Text style={x.sandbox}>SANDBOX · NO REAL MONEY MOVEMENT</Text>
  </ScrollView>
 </SafeAreaView>
}

function AuthField({label,icon,value,onChange,placeholder,secure,rightIcon,onRightPress,keyboardType,maxLength}:{label:string;icon:string;value:string;onChange:(v:string)=>void;placeholder?:string;secure?:boolean;rightIcon?:string;onRightPress?:()=>void;keyboardType?:any;maxLength?:number}){
 return <View style={x.field}>
  <Text style={x.label}>{label}</Text>
  <View style={x.inputWrap}>
   <Ionicons name={icon as any} size={18} color="#73839A"/>
   <TextInput style={x.input} value={value} onChangeText={onChange} placeholder={placeholder} placeholderTextColor="#9AA4AD" secureTextEntry={secure} autoCapitalize="none" keyboardType={keyboardType} maxLength={maxLength}/>
   {rightIcon&&<Pressable onPress={onRightPress} hitSlop={8}><Ionicons name={rightIcon as any} size={19} color="#73839A"/></Pressable>}
  </View>
 </View>
}

function Field({label,value,onChange,placeholder,secure}:{label:string;value:string;onChange:(v:string)=>void;placeholder?:string;secure?:boolean}){
 return <View style={x.field}><Text style={x.label}>{label}</Text><TextInput style={x.input} value={value} onChangeText={onChange} placeholder={placeholder} placeholderTextColor="#9AA4AD" secureTextEntry={secure} autoCapitalize="none"/></View>
}

const x=StyleSheet.create({
 app:{flex:1,backgroundColor:"#F5F8FC"},loading:{flex:1,backgroundColor:"#F5F8FC",alignItems:"center",justifyContent:"center"},
 auth:{flex:1,backgroundColor:"#FDFEFF"},authBody:{minHeight:"100%",paddingHorizontal:26,paddingTop:26,paddingBottom:32},
 splash:{flex:1,backgroundColor:"#FDFEFF",alignItems:"center",justifyContent:"center",overflow:"hidden"},
 splashTagline:{fontSize:16,fontFamily:"GoogleSansFlex_400Regular",color:"#24365C",marginTop:2},
 splashBottom:{position:"absolute",bottom:110,alignItems:"center"},
 splashLoading:{fontSize:10,fontFamily:"GoogleSansFlex_400Regular",color:"#8793A5",marginTop:12},
 loaderRing:{width:54,height:54,borderRadius:27,borderWidth:6,borderColor:"#DCE8FB",borderTopColor:"#0B63E8",transform:[{rotate:"-35deg"}],alignItems:"center",justifyContent:"center"},
 loaderGap:{width:40,height:40,borderRadius:20,backgroundColor:"#FDFEFF"},
 splashArcOne:{position:"absolute",width:300,height:300,borderRadius:150,borderWidth:28,borderColor:"#EEF4FD",left:-210,top:120},
 splashArcTwo:{position:"absolute",width:270,height:270,borderRadius:135,borderWidth:28,borderColor:"#F1F6FD",right:-185,bottom:-100},
 splashArcThree:{position:"absolute",width:190,height:190,borderRadius:95,borderWidth:24,borderColor:"#F5F8FD",left:-95,bottom:150},
 authLogo:{alignSelf:"center",marginBottom:34,marginTop:4},authDecorOne:{position:"absolute",width:230,height:230,borderRadius:115,borderWidth:38,borderColor:"#EFF5FD",left:-155,top:85},authDecorTwo:{position:"absolute",width:220,height:220,borderRadius:110,borderWidth:32,borderColor:"#F2F6FC",right:-145,bottom:-80},authDecorThree:{position:"absolute",width:125,height:125,borderRadius:63,borderWidth:24,borderColor:"#F5F8FD",left:-80,bottom:150},
 authTitle:{fontSize:29,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#17346E",marginTop:4},authSub:{fontSize:14,fontFamily:"GoogleSansFlex_400Regular",color:"#7D8EA8",marginTop:7,marginBottom:25},
 field:{marginBottom:14},label:{fontSize:10,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#596B82",marginBottom:7},inputWrap:{height:54,borderWidth:1,borderColor:"#D9E3F0",borderRadius:13,backgroundColor:"#FFFFFF",paddingHorizontal:14,flexDirection:"row",alignItems:"center",gap:10},input:{flex:1,height:52,paddingHorizontal:0,fontSize:14,fontFamily:"GoogleSansFlex_400Regular",color:"#172C49"},
 forgot:{alignItems:"flex-end",marginTop:-3,marginBottom:6},forgotText:{fontSize:11,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#0B63E8"},orRow:{flexDirection:"row",alignItems:"center",gap:10,marginTop:20},orLine:{flex:1,height:1,backgroundColor:"#E1E7EF"},orText:{fontSize:8,fontFamily:"GoogleSansFlex_500Medium",fontWeight:"500",color:"#8290A2"},socialRow:{flexDirection:"row",gap:12,marginTop:14},socialButton:{height:48,flex:1,borderWidth:1,borderColor:"#D9E3F0",borderRadius:12,backgroundColor:"#FFFFFF",flexDirection:"row",alignItems:"center",justifyContent:"center",gap:9},socialText:{fontSize:12,fontFamily:"GoogleSansFlex_500Medium",fontWeight:"500",color:"#26384F"},googleG:{fontSize:18,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#4285F4"},button:{height:52,borderRadius:13,backgroundColor:"#0B4CCB",alignItems:"center",justifyContent:"center",marginTop:7},buttonText:{fontSize:14,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#fff"},link:{alignItems:"center",paddingVertical:17},linkText:{fontSize:12,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#0B4CCB"},sandbox:{textAlign:"center",fontSize:8,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",letterSpacing:1.1,color:"#9AA8BA",marginTop:18},
 registrationCard:{backgroundColor:"#F9FBFF",borderWidth:1,borderColor:"#D9E3F0",borderRadius:20,padding:20,marginBottom:12},registrationEyebrow:{fontSize:9,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",letterSpacing:1.2,color:"#3E765D"},registrationTitle:{fontSize:18,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#1E2C42",marginTop:7},registrationNumber:{fontSize:28,fontFamily:"GoogleSansFlex_900Black",fontWeight:"900",color:"#123B86",letterSpacing:.5,marginTop:9},registrationHint:{fontSize:10,fontFamily:"GoogleSansFlex_400Regular",color:"#7B8790",lineHeight:16,marginTop:8,marginBottom:10}
});
