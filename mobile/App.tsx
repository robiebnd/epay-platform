import React,{useEffect,useRef,useState} from "react";
import {ActivityIndicator,Alert,ScrollView,StyleSheet,View,Pressable,Platform,Image} from "react-native";
import {SafeAreaProvider,SafeAreaView} from "react-native-safe-area-context";
import AsyncStorage from "@react-native-async-storage/async-storage";
import * as SecureStore from "expo-secure-store";

import {StatusBar} from "expo-status-bar";
import {Ionicons} from "@expo/vector-icons";
import ReferenceBankingUI from "./ReferenceBankingUI";
import {API_VERSION, Amount} from "./money";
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
import * as Notifications from "expo-notifications";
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
Notifications.setNotificationHandler({handleNotification:async()=>({shouldShowBanner:true,shouldShowList:true,shouldPlaySound:true,shouldSetBadge:true})});
const key=()=> "mobile-"+Date.now()+"-"+Math.random().toString(36).slice(2,12);

async function api(path:string,init:RequestInit={},token?:string){
 const h=new Headers(init.headers);
 h.set("Content-Type","application/json");
 // Opt in to the dated API version: amounts arrive as exact decimal strings.
 h.set("E-Pay-Version",API_VERSION);
 if(token)h.set("Authorization","Bearer "+token);
 const r=await fetch(API+path,{...init,headers:h});
 const raw=await r.text();
 let b:any={};
 try{b=raw?JSON.parse(raw):{}}catch{}
 if(!r.ok){const err:any=new Error(b.code||b.error||b.message||"Request failed ("+r.status+")");err.status=r.status;throw err}
 return b;
}

type Auth={token:string;refreshToken:string;userNumber:string};
type Wallet={walletNumber:string;currencyCode:string;ledgerBalance:Amount;availableBalance:Amount;status:string};
type Customer={firstName:string;lastName:string;customerNumber:string};
type Entry={transactionNumber:string;transactionType:string;status:string;direction:string;amount:Amount;currencyCode:string;reference:string;description:string;createdAt:string};
type QrVoucher={voucherReference:string;amount:Amount;currencyCode:string;status:string;qrPayload:string;expiresAt:string;claimedAt?:string|null};
type Withdrawal={withdrawalReference:string;amount:Amount;currencyCode:string;status:string;qrPayload:string;createdAt:string;expiresAt:string;completedAt?:string|null};
type AgentWithdrawal={withdrawalReference:string;amount:Amount;currencyCode:string;status:string;createdAt:string;expiresAt:string};
type Statement={entries:Entry[];hasNext?:boolean;availableBalance?:Amount;ledgerBalance?:Amount;currencyCode?:string};
type Beneficiary={id:string;walletNumber:string;nickname:string;status:string};
type Transfer={paymentNumber:string;transactionNumber:string;status:string;currencyCode:string;amount:Amount};
type FeeQuote={amount:Amount;fee:Amount;tax:Amount;total:Amount;currencyCode:string;channel:string;paymentMethod:string;policyCode:string};
type PaymentDetail={paymentNumber:string;transactionNumber:string;status:string;channel:string;paymentMethod:string;payerType:string;payeeType:string;amount:Amount;feeAmount:Amount;taxAmount:Amount;totalAmount:Amount;currencyCode:string;reference:string;description:string;createdAt:string;completedAt:string};
type NotificationItem={id:string;title:string;message:string;category:string;resourceType?:string|null;resourceId?:string|null;read:boolean;readAt?:string|null;createdAt:string};
type NotificationInbox={items:NotificationItem[];unreadCount:number};

export default function App(){
 const [fontsLoaded,fontError]=useFonts({GoogleSansFlex_400Regular,GoogleSansFlex_500Medium,GoogleSansFlex_600SemiBold,GoogleSansFlex_700Bold,GoogleSansFlex_800ExtraBold,GoogleSansFlex_900Black});
 const [auth,setAuth]=useState<Auth|null>(null);
 const [wallet,setWallet]=useState<Wallet|null>(null);
 const [customer,setCustomer]=useState<Customer|null>(null);
 const [entries,setEntries]=useState<Entry[]>([]);
 const [beneficiaries,setBeneficiaries]=useState<Beneficiary[]>([]);
 const [notificationInbox,setNotificationInbox]=useState<NotificationInbox>({items:[],unreadCount:0});
 const [loading,setLoading]=useState(true);
 const [splash,setSplash]=useState(true);
 const [onboarding,setOnboarding]=useState<boolean|null>(null);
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

 const authRef=useRef<Auth|null>(null);
 const refreshPromiseRef=useRef<Promise<Auth>|null>(null);
 const transferIdempotencyRef=useRef<{fingerprint:string;key:string}|null>(null);
 const voucherIdempotencyRef=useRef<{fingerprint:string;key:string}|null>(null);
 const withdrawalIdempotencyRef=useRef<{fingerprint:string;key:string}|null>(null);

 useEffect(()=>{
  let mounted=true;
  const load=async()=>{
   try{
    const v=await SecureStore.getItemAsync("epay.auth");
    if(!mounted)return;
    const seen=await AsyncStorage.getItem("epay.onboarding.version");
    if(!mounted)return;
    setOnboarding(seen==="v2");
    if(v){
     const a=JSON.parse(v) as Auth;
     authRef.current=a;
     setAuth(a);
     await refresh(a);
    }
   }catch(e:any){
    if(mounted){
     await SecureStore.deleteItemAsync("epay.auth");
     authRef.current=null;
     setAuth(null);
    }
   }finally{
    if(mounted)setLoading(false);
   }
  };
  load();
  const timer=setTimeout(()=>setSplash(false),1100);
  return()=>{mounted=false;clearTimeout(timer)};
 },[]);
 
 useEffect(()=>{
  if(auth)registerPushDevice().catch(()=>{});
 },[auth?.userNumber]);

 useEffect(()=>{
  if(!auth?.userNumber)return;
  const refreshInbox=()=>{
   authApi("/api/v1/notifications")
    .then((inbox)=>setNotificationInbox(inbox as NotificationInbox))
    .catch(()=>{});
  };
  const received=Notifications.addNotificationReceivedListener(refreshInbox);
  const response=Notifications.addNotificationResponseReceivedListener(refreshInbox);
  return()=>{
   received.remove();
   response.remove();
  };
 },[auth?.userNumber]);

 async function refreshSession(current:Auth):Promise<Auth>{
  if(refreshPromiseRef.current)return refreshPromiseRef.current;
  refreshPromiseRef.current=(async()=>{
   const next=await api("/api/v1/auth/refresh",{
    method:"POST",
    body:JSON.stringify({refreshToken:current.refreshToken})
   });
   const a={token:next.token,refreshToken:next.refreshToken,userNumber:next.userNumber};
   await SecureStore.setItemAsync("epay.auth",JSON.stringify(a));
   authRef.current=a;
   setAuth(a);
   return a;
  })().finally(()=>{refreshPromiseRef.current=null});
  return refreshPromiseRef.current;
 }

 async function authApi(path:string,init:RequestInit={},current:Auth|null=authRef.current){
  if(!current)throw new Error("NOT_AUTHENTICATED");
  try{
   return await api(path,init,current.token);
  }catch(e:any){
   // A 403 is an authorization denial, not an expired access token.
   // Refreshing on 403 can rotate the session and replay a forbidden action.
   if(e.status!==401)throw e;
   let next:Auth;
   try{
    next=await refreshSession(current);
   }catch(refreshError:any){
    // Only clear a session when the server explicitly rejects its refresh
    // credential. Preserve the signed-in state for transient network errors.
    if(refreshError?.status===400||refreshError?.status===401||refreshError?.status===403){
     await SecureStore.deleteItemAsync("epay.auth");
     authRef.current=null;
     setAuth(null);
     setWallet(null);
     setCustomer(null);
     setEntries([]);
     setBeneficiaries([]);
     throw new Error("Your session has expired. Please sign in again.");
    }
    throw refreshError;
   }
   try{
    return await api(path,init,next.token);
   }catch(retryError:any){
    if(retryError?.status===401){
     await SecureStore.deleteItemAsync("epay.auth");
     authRef.current=null;
     setAuth(null);
     setWallet(null);
     setCustomer(null);
     setEntries([]);
     setBeneficiaries([]);
     throw new Error("Your session has expired. Please sign in again.");
    }
    throw retryError;
   }
  }
 }

 async function getFullStatement():Promise<Statement>{
  const pageSize=100;
  const all:Entry[]=[];
  let page=0;
  let hasNext=true;
  let latest:Statement|null=null;
  while(hasNext&&page<100){
   const result=await authApi("/api/v1/wallets/me/statement?currencyCode=USD&page="+page+"&size="+pageSize) as Statement;
   latest=result;
   all.push(...(result.entries||[]));
   hasNext=Boolean(result.hasNext);
   page+=1;
  }
  if(hasNext)throw new Error("STATEMENT_TOO_LARGE_TO_EXPORT");
  return {...(latest||{}),entries:all,hasNext:false};
 }

 async function refresh(current:Auth|null=authRef.current):Promise<boolean>{
  if(!current)return false;
  try{
   // A previous request may rotate the refresh token. Use the newest session
   // for every subsequent request in this refresh sequence.
   const activeAuth=()=>authRef.current||current;
   const w=await authApi("/api/v1/wallets/me",{},activeAuth());
   const s=await authApi("/api/v1/wallets/me/statement",{},activeAuth());
   const b=await authApi("/api/v1/beneficiaries",{},activeAuth());
   const cust=await authApi("/api/v1/customers/me",{},activeAuth());
   const inbox=await authApi("/api/v1/notifications",{},activeAuth()) as NotificationInbox;
   setWallet(w);
   setEntries((s as Statement).entries||[]);
   setBeneficiaries((b as Beneficiary[])||[]);
   setCustomer(cust as Customer);
   setNotificationInbox(inbox);
   return true;
  }catch(e:any){
   if(e.message!=="NOT_AUTHENTICATED")Alert.alert("e-Pay",e.message);
   return false;
  }
 }

 async function login(){
  try{
   setBusy(true);
   let deviceId=await AsyncStorage.getItem("epay.device.id");
   if(!deviceId){deviceId="dev-"+Date.now()+"-"+Math.random().toString(36).slice(2,14);await AsyncStorage.setItem("epay.device.id",deviceId)}
   const r=await api("/api/v1/auth/login",{method:"POST",body:JSON.stringify({userNumber:user,password,deviceIdentifier:deviceId,deviceFingerprint:"mobile-installation",platform:Platform.OS,model:"unknown",osVersion:"unknown",appVersion:"0.1.0"})});
   if(r.otpRequired){setOtpChallenge(r.challengeId||null);setOtpCode("");if(!r.challengeId)throw new Error("DEVICE_VERIFICATION_CHALLENGE_MISSING");return}
   const a={token:r.token,refreshToken:r.refreshToken,userNumber:r.userNumber};
   await SecureStore.setItemAsync("epay.auth",JSON.stringify(a));
   authRef.current=a;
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
   authRef.current=a;
   setOtpChallenge(null);setOtpCode("");setAuth(a);
   await refresh(a);
  }catch(e:any){Alert.alert("Verification failed",e.message)}finally{setBusy(false)}
 }

 async function register(){
  try{
   const normalizedName=first.trim();
   const normalizedLast=last.trim();
   let normalizedPhone=phone.trim().replace(/[\s()-]/g,"");
   if(/^0[1-9]\d{8}$/.test(normalizedPhone))normalizedPhone="+263"+normalizedPhone.slice(1);
   else if(/^263[1-9]\d{8}$/.test(normalizedPhone))normalizedPhone="+"+normalizedPhone;
   if(!normalizedName||!normalizedLast)throw new Error("Enter your first and last name.");
   if(!/^\+?[1-9]\d{8,14}$/.test(normalizedPhone))throw new Error("Enter a valid mobile number, for example +263 77 123 4567.");
   if(password.length<8)throw new Error("Password must be at least 8 characters.");
   setBusy(true);
   const r=await api("/api/v1/auth/register",{method:"POST",body:JSON.stringify({firstName:normalizedName,middleName:"",lastName:normalizedLast,password,nationality:"Zimbabwean",countryOfResidence:"Zimbabwe",phoneNumber:normalizedPhone})});
   setRegisteredEpayNumber(r.userNumber);
  }catch(e:any){Alert.alert("Registration failed",e.message)}finally{setBusy(false)}
 }

 async function quoteTransfer(recipient:string,amount:Amount):Promise<FeeQuote|null>{
  if(!auth)return null;
  try{
   const r=await authApi("/api/v1/transfers/quote",{method:"POST",body:JSON.stringify({recipientWalletNumber:recipient,amount,currencyCode:"USD",reference:"Fee quote"})});
   return r as FeeQuote;
  }catch(e:any){Alert.alert("Fee quote unavailable",e.message);return null}
 }

 async function send(recipient:string,amount:Amount,reference:string,pin:string):Promise<Transfer|null>{
  if(!auth)return null;
  try{
   setBusy(true);
   const fingerprint=JSON.stringify([recipient,amount,reference||"Personal transfer"]);
   if(!transferIdempotencyRef.current||transferIdempotencyRef.current.fingerprint!==fingerprint)transferIdempotencyRef.current={fingerprint,key:key()};
   const r=await authApi("/api/v1/transfers",{method:"POST",headers:{"Idempotency-Key":transferIdempotencyRef.current.key,"X-Transaction-PIN":pin},body:JSON.stringify({recipientWalletNumber:recipient,amount,currencyCode:"USD",reference:reference||"Personal transfer"})});
   const refreshed=await refresh();
   if(refreshed)transferIdempotencyRef.current=null;
   return r as Transfer;
  }catch(e:any){Alert.alert("Payment failed",e.message);return null}finally{setBusy(false)}
 }

 async function fund(amount:Amount){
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

 async function createQrVoucher(amount:Amount,password:string,transactionPin:string,expiresInMinutes:number){
  if(!auth)throw new Error("NOT_AUTHENTICATED");
  setBusy(true);
  try{
   const fingerprint=JSON.stringify([amount,password,expiresInMinutes]);
   if(!voucherIdempotencyRef.current||voucherIdempotencyRef.current.fingerprint!==fingerprint)voucherIdempotencyRef.current={fingerprint,key:key()};
   const result=await authApi("/api/v1/qr-vouchers",{method:"POST",headers:{"Idempotency-Key":voucherIdempotencyRef.current.key},body:JSON.stringify({amount,currencyCode:"USD",password,transactionPin,expiresInMinutes})});
   const refreshed=await refresh();
   if(refreshed)voucherIdempotencyRef.current=null;
   return result;
  }finally{setBusy(false)}
 }

 async function getQrVouchers():Promise<any[]>{
  if(!auth)throw new Error("NOT_AUTHENTICATED");
  return await authApi("/api/v1/qr-vouchers") as any[];
 }

 async function cancelQrVoucher(voucherReference:string){
  if(!auth)throw new Error("NOT_AUTHENTICATED");
  setBusy(true);
  try{
   const result=await authApi("/api/v1/qr-vouchers/"+encodeURIComponent(voucherReference)+"/cancel",{method:"POST"});
   await refresh();
   return result;
  }finally{setBusy(false)}
 }

 async function claimQrVoucher(voucherReference:string,password:string){
  if(!auth)throw new Error("NOT_AUTHENTICATED");
  setBusy(true);
  try{
   const result=await authApi("/api/v1/qr-vouchers/claim",{method:"POST",body:JSON.stringify({voucherReference,password})});
   await refresh();
   return result;
  }finally{setBusy(false)}
 }

 async function createWithdrawal(amount:Amount,transactionPin:string,agentCode:string){
  if(!auth)throw new Error("NOT_AUTHENTICATED");
  setBusy(true);
  try{
   const fingerprint=JSON.stringify([amount,"USD",agentCode.trim().toUpperCase()]);
   if(!withdrawalIdempotencyRef.current||withdrawalIdempotencyRef.current.fingerprint!==fingerprint)withdrawalIdempotencyRef.current={fingerprint,key:key()};
   const result=await authApi("/api/v1/withdrawals",{method:"POST",headers:{"Idempotency-Key":withdrawalIdempotencyRef.current.key},body:JSON.stringify({amount,currencyCode:"USD",transactionPin,agentCode:agentCode.trim().toUpperCase()})});
   const refreshed=await refresh();
   if(refreshed)withdrawalIdempotencyRef.current=null;
   return result as Withdrawal;
  }finally{setBusy(false)}
 }

 async function getWithdrawals():Promise<Withdrawal[]>{
  if(!auth)throw new Error("NOT_AUTHENTICATED");
  return await authApi("/api/v1/withdrawals") as Withdrawal[];
 }

 async function cancelWithdrawal(reference:string){
  if(!auth)throw new Error("NOT_AUTHENTICATED");
  setBusy(true);
  try{
   const result=await authApi("/api/v1/withdrawals/"+encodeURIComponent(reference)+"/cancel",{method:"POST"});
   await refresh();
   return result as Withdrawal;
  }finally{setBusy(false)}
 }

 async function getAgentCashouts():Promise<AgentWithdrawal[]>{
  if(!auth)throw new Error("NOT_AUTHENTICATED");
  return await authApi("/api/v1/agent/cashouts") as AgentWithdrawal[];
 }

 async function redeemAgentCashout(withdrawalReference:string,transactionPin:string):Promise<Withdrawal>{
  if(!auth)throw new Error("NOT_AUTHENTICATED");
  setBusy(true);
  try{
   const result=await authApi("/api/v1/agent/cashouts/redeem",{method:"POST",body:JSON.stringify({withdrawalReference,transactionPin})}) as Withdrawal;
   await refresh();
   return result;
  }finally{setBusy(false)}
 }


 async function registerPushDevice(){
  const projectId=(Constants.expoConfig?.extra as any)?.eas?.projectId||(Constants as any).easConfig?.projectId;
  // Expo push tokens require an EAS project ID; in-app notifications remain available without it.
  if(!projectId||!authRef.current)return;
  if(Platform.OS==="android"){
   await Notifications.setNotificationChannelAsync("epay-account-updates",{name:"Account updates",importance:Notifications.AndroidImportance.HIGH});
  }
  const existing=await Notifications.getPermissionsAsync();
  const permission=existing.status==="granted"?existing:await Notifications.requestPermissionsAsync();
  if(permission.status!=="granted")return;
  const token=await Notifications.getExpoPushTokenAsync({projectId});
  await authApi("/api/v1/notifications/device",{method:"POST",body:JSON.stringify({expoPushToken:token.data,platform:Platform.OS})});
 }

 async function getNotifications():Promise<NotificationInbox>{
  const inbox=await authApi("/api/v1/notifications") as NotificationInbox;
  setNotificationInbox(inbox);
  return inbox;
 }

 async function markNotificationRead(id:string){
  const updated=await authApi("/api/v1/notifications/"+encodeURIComponent(id)+"/read",{method:"POST"}) as NotificationItem;
  setNotificationInbox(current=>{
   const items=current.items.map(item=>item.id===updated.id?updated:item);
   return {...current,items,unreadCount:items.filter(item=>!item.read).length};
  });
 }

 async function markAllNotificationsRead(){
  await authApi("/api/v1/notifications/read-all",{method:"POST"});
  setNotificationInbox(current=>({...current,items:current.items.map(item=>({...item,read:true,readAt:item.readAt||new Date().toISOString()})),unreadCount:0}));
 }

 async function paymentDetail(paymentNumber:string):Promise<PaymentDetail|null>{
  if(!auth)return null;
  try{return await authApi("/api/v1/payments/"+encodeURIComponent(paymentNumber)) as PaymentDetail}
  catch(e:any){Alert.alert("Payment details",e.message);return null}
 }

 async function logout(){
  const current=authRef.current;
  if(current){try{await api("/api/v1/auth/logout",{method:"POST"},current.token)}catch{}}
  await SecureStore.deleteItemAsync("epay.auth");
  authRef.current=null;
  setAuth(null);setWallet(null);setCustomer(null);setWallet(null);setEntries([]);setBeneficiaries([]);
 }

 if((!fontsLoaded&&!fontError)||loading||splash||onboarding===null)return <Splash/>;
 if(!onboarding)return <Onboarding onDone={async()=>{await AsyncStorage.setItem("epay.onboarding.version","v2");setOnboarding(true)}}/>;
 if(!auth)return <SafeAreaProvider><Auth mode={mode} registeredEpayNumber={registeredEpayNumber} onDismissRegistration={()=>setRegisteredEpayNumber(null)} busy={busy} user={user} password={password} first={first} last={last} phone={phone} otpChallenge={otpChallenge} otpCode={otpCode} setOtpCode={setOtpCode} setUser={setUser} setPassword={setPassword} setFirst={setFirst} setLast={setLast} onLogin={login} onVerifyDevice={verifyDevice} onRegister={register} setPhone={setPhone} onMode={setMode}/></SafeAreaProvider>;

 return <SafeAreaProvider><SafeAreaView style={x.app}>
  <StatusBar style="dark"/>
  <ReferenceBankingUI
   customer={customer}
   wallet={wallet}
   entries={entries}
   beneficiaries={beneficiaries}
   busy={busy}
   onRefresh={async()=>{await refresh()}}
   onSendMoney={send}
   onQuoteTransfer={quoteTransfer}
   onFundMoney={fund}
   onSetPin={setPin}
   onLogout={logout}
   onAddBeneficiary={addBeneficiary}
   onRemoveBeneficiary={removeBeneficiary}
   onPaymentDetail={paymentDetail}
   onGetFullStatement={getFullStatement}
   onCreateQrVoucher={createQrVoucher}
   onClaimQrVoucher={claimQrVoucher}
   onGetQrVouchers={getQrVouchers}
   onCancelQrVoucher={cancelQrVoucher}
   onCreateWithdrawal={createWithdrawal}
   onGetWithdrawals={getWithdrawals}
   onCancelWithdrawal={cancelWithdrawal}
   onGetAgentCashouts={getAgentCashouts}
   onRedeemAgentCashout={redeemAgentCashout}
   notificationInbox={notificationInbox}
   onGetNotifications={getNotifications}
   onMarkNotificationRead={markNotificationRead}
   onMarkAllNotificationsRead={markAllNotificationsRead}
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

function Onboarding({onDone}:{onDone:()=>void}){
 const [page,setPage]=useState(0);
 const pages=[
  {title:"Move money\ninstantly with e-Pay",kind:"person"},
  {title:"One Place\nFor Every Payment.",kind:"card"}
 ];
 const p=pages[page];
 const next=()=>page===pages.length-1?onDone():setPage(page+1);
 return <SafeAreaView style={[x.onboarding,{backgroundColor:"#EAF3FF"}]}>
  <StatusBar style="dark"/>
  <View style={[x.welcomeTop,{paddingHorizontal:24,paddingTop:page===0?0:8}]}>
   {page===1?<View style={[x.onboardingProgress,{flex:1}]}>{[0,1,2,3].map((i)=><View key={i} style={[x.onboardingLine,{backgroundColor:i<3?"#213764":"#AEBBD0"}]}/>)}</View>:<View style={{height:4}}/>}
   {page===1?<View style={{width:20}}/>:null}
  </View>
  <View style={[x.welcomeContent,{flex:1,paddingTop:page===0?2:8,justifyContent:"flex-start",alignItems:"stretch"}]}>
   {page===1&&<View style={{flexDirection:"row",alignItems:"center",alignSelf:"stretch",paddingHorizontal:24,marginBottom:25}}><EpayLogo width={132} height={54}/><View style={{flex:1}}/><Pressable onPress={onDone} hitSlop={12}><Text style={x.welcomeSkip}>Skip</Text></Pressable></View>}
   <Text style={[x.welcomeTitle,{color:"#213764",marginHorizontal:24,marginTop:page===0?18:0,fontSize:page===0?30:31,lineHeight:page===0?36:38,textAlign:"center",alignSelf:"stretch"}]}>{p.title}</Text>
   <View style={[x.welcomeArt,{flex:1,width:"100%",marginTop:page===0?0:12,marginBottom:0,overflow:"hidden",borderRadius:page===1?26:0,backgroundColor:page===0?"#BFD9F5":"#D7E8FF"}]}>
    {p.kind==="person"?<WelcomePersonVisual/>:<WelcomeCardVisual/>}
   </View>
  </View>
  <View style={[x.welcomeBottom,{paddingHorizontal:24,paddingBottom:18,backgroundColor:"#EAF3FF"}]}>
   <View style={x.welcomeDots}><View style={[x.welcomeDot,page===0&&x.welcomeDotActive]}/><View style={[x.welcomeDot,page===1&&x.welcomeDotActive]}/></View>
   <Pressable style={x.welcomeNext} onPress={next}><Text style={x.welcomeNextText}>{page===1?"Get Started":"Continue"}</Text><Ionicons name="arrow-forward" size={18} color="#FFFFFF"/></Pressable>
  </View>
 </SafeAreaView>
}
function WelcomePersonVisual(){return <Image source={require("./assets/welcome-person.jpg")} resizeMode="cover" style={{width:"100%",height:"100%"}} accessibilityLabel="e-Pay welcome: woman using her phone"/>}
function WelcomeCardVisual(){return <View style={{flex:1,width:"100%",alignItems:"center",justifyContent:"center",paddingHorizontal:18,paddingVertical:12,backgroundColor:"#D7E8FF"}}>
 <Image source={require("./assets/payment-card.jpg")} resizeMode="contain" style={{width:"100%",height:undefined,aspectRatio:1.45,maxHeight:340}} accessibilityLabel="e-Pay payment card"/>
 </View>}
function GrowthVisual(){return <View style={x.growthPanel}><View style={x.visualRow}><Text style={x.visualLabel}>Earning Activity</Text><Text style={x.visualLabel}>This Week⌄</Text></View><Text style={x.growthAmount}>$7.3K</Text><Text style={x.growthUp}>↗ +4.2%</Text><View style={x.chart}><View style={x.chartBar}/><View style={x.chartDot}/>{[1,2,3,4,5,6,7].map(i=><Text key={i} style={x.day}>{["S","M","T","W","T","F","S"][i-1]}</Text>)}</View><View style={x.metricRow}><Metric label="Total Revenue" value="$19,270.56" up="+8%"/><Metric label="Monthly Expense" value="$7,142.81" up="-3%"/></View></View>}
function Metric({label,value,up}:{label:string;value:string;up:string}){return <View style={x.metric}><Text style={x.metricLabel}>{label}</Text><Text style={x.metricValue}>{value}</Text><Text style={x.metricPill}>{up}</Text></View>}
function WalletVisual(){return <View style={x.walletVisual}><View style={x.walletCard}><View style={x.walletChip}><Text style={x.flag}>🇺🇸</Text><Text style={x.walletCurrency}>US Dollar</Text></View><Text style={x.visa}>VISA</Text><Text style={x.walletLabel}>Your balance</Text><Text style={x.walletAmount}>$40,500.80</Text><View style={x.walletMeta}><Text style={x.walletMetaText}>Account number\n**** 9934</Text><Text style={x.walletMetaText}>Valid Thru\n05/28</Text></View></View></View>}
function BillsVisual(){return <View style={x.billsVisual}><View style={x.billOrbit}><Ionicons name="flash-outline" size={20} color="#183E76"/></View><View style={x.billCard}><View style={x.billLogo}><Ionicons name="cafe-outline" size={18} color="#FFFFFF"/></View><View style={{flex:1}}><Text style={x.billName}>Saved Biller</Text><Text style={x.billSub}>Coffee & Bakery</Text></View><Text style={x.billPrice}>$1.99</Text></View></View>}
function CardVisual(){return <View style={x.cardVisual}><View style={x.bankCard}><Text style={x.cardBrand}>VISA</Text><View style={x.cardChip}/><Text style={x.cardNumber}>e-pay</Text></View></View>}

function Auth({mode,busy,user,password,first,last,phone,otpChallenge,otpCode,registeredEpayNumber,setOtpCode,setUser,setPassword,setFirst,setLast,setPhone,onLogin,onVerifyDevice,onRegister,onMode,onDismissRegistration}:{mode:"login"|"register";busy:boolean;user:string;password:string;first:string;last:string;phone:string;otpChallenge:string|null;otpCode:string;registeredEpayNumber:string|null;setOtpCode:(v:string)=>void;setUser:(v:string)=>void;setPassword:(v:string)=>void;setFirst:(v:string)=>void;setLast:(v:string)=>void;setPhone:(v:string)=>void;onLogin:()=>void;onVerifyDevice:()=>void;onRegister:()=>void;onMode:(v:"login"|"register")=>void;onDismissRegistration:()=>void}){
 const [showPassword,setShowPassword]=useState(false);
 const [remember,setRemember]=useState(true);
 return <SafeAreaView style={x.auth}>
  <StatusBar style="dark"/>
  <ScrollView showsVerticalScrollIndicator={false} keyboardShouldPersistTaps="handled" contentContainerStyle={x.authBody}>
   <View pointerEvents="none" style={x.loginGlowTop}/><View pointerEvents="none" style={x.loginGlowBottom}/>
   <View style={x.loginBrand}><EpayLogo width={210} height={86}/></View>
   <Text style={x.authTitle}>{otpChallenge?"Verify your device":mode==="login"?"Welcome Back":"Create Account"}</Text>
   <Text style={x.authSub}>{otpChallenge?"Enter the 6-digit verification code. In development mode, use the configured sandbox code from the backend configuration or logs; SMS delivery is not connected.":mode==="login"?"Sign in to manage payments, cards, transfers, and your finances securely.":"Create your e-Pay account to enjoy secure banking and instant payments."}</Text>

   {registeredEpayNumber&&mode==="register"&&<View style={x.registrationCard}>
    <Text style={x.registrationEyebrow}>ACCOUNT CREATED</Text><Text style={x.registrationTitle}>Your e-Pay number</Text><Text style={x.registrationNumber}>{registeredEpayNumber}</Text><Text style={x.registrationHint}>Save this number. You will use it to sign in to your e-Pay wallet.</Text>
    <Pressable style={x.button} onPress={()=>{setUser(registeredEpayNumber);onDismissRegistration();onMode("login")}}><Text style={x.buttonText}>Continue to sign in</Text></Pressable>
   </View>}

   {otpChallenge?<View style={x.formArea}>
    <Field icon="mail-outline" label="Verification code" value={otpCode} onChange={setOtpCode} placeholder="Enter verification code" keyboardType="number-pad" maxLength={6}/>
    <Pressable style={x.button} onPress={onVerifyDevice} disabled={busy}>{busy?<ActivityIndicator color="#fff"/>:<Text style={x.buttonText}>Verify Device</Text>}</Pressable>
    <Pressable style={x.link} onPress={onLogin}><Text style={x.linkText}>Send another code</Text></Pressable>
   </View>:registeredEpayNumber&&mode==="register"?null:<View style={x.formArea}>
    {mode==="register"&&<>
      <Field icon="person-outline" label="First name" value={first} onChange={setFirst} placeholder="Enter your first name"/>
      <Field icon="person-outline" label="Last name" value={last} onChange={setLast} placeholder="Enter your last name"/>
      <Field icon="call-outline" label="Mobile number" value={phone} onChange={setPhone} placeholder="+263 77 123 4567" keyboardType="phone-pad"/>
      <Text style={x.authSub}>Use a Zimbabwean mobile number. Local numbers beginning with 0 are converted to +263.</Text>
    </>}
    {mode==="login"&&<Field icon="mail-outline" label="e-Pay number" value={user} onChange={setUser} placeholder="Enter your e-Pay number" keyboardType="default"/>}
    <Field icon="lock-closed-outline" label="Password" value={password} onChange={setPassword} placeholder="Enter Password" secure={!showPassword} trailing onTrailing={()=>setShowPassword(v=>!v)}/>
    <View style={x.loginOptions}><Pressable style={x.rememberRow} onPress={()=>setRemember(v=>!v)}><View style={[x.rememberBox,remember&&x.rememberBoxChecked]}>{remember&&<Ionicons name="checkmark" size={12} color="#FFFFFF"/>}</View><Text style={x.rememberText}>Remember Password</Text></Pressable>{mode==="login"&&<Pressable onPress={()=>Alert.alert("Forgot password","Password recovery will be available when the account recovery service is connected.")}><Text style={x.forgotText}>Forgot Password</Text></Pressable>}</View>
    <Pressable style={x.button} onPress={mode==="login"?onLogin:onRegister} disabled={busy||(mode==="register"&&(!first.trim()||!last.trim()||!phone.trim()||password.length<8))}>{busy?<ActivityIndicator color="#fff"/>:<Text style={x.buttonText}>{mode==="login"?"Sign In":"Create Account"}</Text>}</Pressable>
    <>
      <View style={x.orRow}><View style={x.orLine}/><Text style={x.orText}>Or</Text><View style={x.orLine}/></View>
      <Pressable style={x.socialButton} onPress={()=>Alert.alert("Google sign-in","Google sign-in is not connected yet.")}><Ionicons name="logo-google" size={19} color="#4285F4"/><Text style={x.socialText}>Continue with Google</Text></Pressable>
      <Pressable style={[x.socialButton,x.appleButton]} onPress={()=>Alert.alert("Apple sign-in","Apple sign-in is not connected yet.")}><Ionicons name="logo-apple" size={21} color="#111827"/><Text style={x.socialText}>Continue with Apple</Text></Pressable>
    </>
   </View>}
   <Pressable style={x.link} onPress={()=>onMode(mode==="login"?"register":"login")}><Text style={x.footerPrompt}>{mode==="login"?"Don't have an account? ":"Already have an account? "}<Text style={x.linkText}>{mode==="login"?"Sign Up":"Sign In"}</Text></Text></Pressable>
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
 app:{flex:1,backgroundColor:"#F5F8FC"},welcomeTop:{flexDirection:"row",alignItems:"center",gap:18,paddingHorizontal:25,paddingTop:8},welcomeSkip:{fontSize:12,fontFamily:"GoogleSansFlex_600SemiBold",color:"#30496F"},welcomeContent:{flex:1,paddingTop:25,alignItems:"center"},welcomeTitle:{fontSize:32,lineHeight:39,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#203762",textAlign:"center",paddingHorizontal:20,letterSpacing:-0.4},welcomeSub:{fontSize:12,lineHeight:18,fontFamily:"GoogleSansFlex_400Regular",color:"#7186A4",textAlign:"center",marginTop:9},welcomeArt:{flex:1,width:"100%",marginTop:10,justifyContent:"flex-end",alignItems:"center"},personScene:{width:"100%",height:"100%",overflow:"hidden",alignItems:"center",justifyContent:"flex-end",backgroundColor:"#C8E0F7"},skyGlowOne:{position:"absolute",width:360,height:420,borderRadius:180,backgroundColor:"#E9F4FF",top:-130,left:-120},skyGlowTwo:{position:"absolute",width:280,height:340,borderRadius:140,backgroundColor:"#A9C9EF",top:-40,right:-160},personHair:{position:"absolute",width:220,height:255,borderRadius:115,backgroundColor:"#30291F",top:35,zIndex:2},personHead:{position:"absolute",top:94,width:145,height:175,borderRadius:70,backgroundColor:"#9B6245",zIndex:3,alignItems:"center"},personHairFringe:{position:"absolute",top:-12,left:0,right:0,height:45,borderTopLeftRadius:55,borderTopRightRadius:55,backgroundColor:"#30291F"},personEyeOne:{position:"absolute",top:83,left:35,width:9,height:5,borderRadius:4,backgroundColor:"#281F1A"},personEyeTwo:{position:"absolute",top:83,right:35,width:9,height:5,borderRadius:4,backgroundColor:"#281F1A"},personNose:{position:"absolute",top:88,width:10,height:26,borderRadius:6,backgroundColor:"#88543D"},personMouth:{position:"absolute",top:124,width:26,height:4,borderRadius:4,backgroundColor:"#633B31"},personNeck:{position:"absolute",bottom:118,width:56,height:76,backgroundColor:"#925A40",zIndex:2},personHoodie:{position:"absolute",bottom:-40,width:340,height:270,borderTopLeftRadius:150,borderTopRightRadius:150,backgroundColor:"#E6EBF0",zIndex:4},personHoodLeft:{position:"absolute",bottom:155,left:"22%",width:75,height:120,borderRadius:38,backgroundColor:"#F6F8FA",transform:[{rotate:"-25deg"}],zIndex:5},personHoodRight:{position:"absolute",bottom:155,right:"22%",width:75,height:120,borderRadius:38,backgroundColor:"#F6F8FA",transform:[{rotate:"25deg"}],zIndex:5},personPhone:{position:"absolute",bottom:82,left:"18%",width:66,height:112,borderRadius:13,backgroundColor:"#17212D",borderWidth:4,borderColor:"#303A46",transform:[{rotate:"-12deg"}],zIndex:7},phoneCamera:{position:"absolute",top:9,left:9,width:9,height:9,borderRadius:5,backgroundColor:"#596A7C"},phoneCameraTwo:{position:"absolute",top:9,left:23,width:7,height:7,borderRadius:4,backgroundColor:"#596A7C"},personHandOne:{position:"absolute",bottom:60,left:"25%",width:125,height:34,borderRadius:18,backgroundColor:"#A66D50",transform:[{rotate:"18deg"}],zIndex:8},personHandTwo:{position:"absolute",bottom:50,left:"39%",width:110,height:30,borderRadius:16,backgroundColor:"#B97C5C",transform:[{rotate:"-12deg"}],zIndex:8},welcomeCardScene:{width:"100%",height:"100%",alignItems:"center",justifyContent:"flex-start",paddingTop:28,backgroundColor:"#EAF3FD"},paymentCard:{width:"76%",height:365,borderRadius:34,backgroundColor:"#587BAA",padding:24,overflow:"hidden",shadowColor:"#173B6D",shadowOpacity:.22,shadowRadius:20,shadowOffset:{width:0,height:10},elevation:7},paymentCardShine:{position:"absolute",width:300,height:320,backgroundColor:"#FFFFFF14",borderRadius:150,top:75,left:-90,transform:[{rotate:"-30deg"}]},paymentChip:{width:43,height:36,borderRadius:7,backgroundColor:"#EDF4FC",marginTop:18,flexDirection:"row",flexWrap:"wrap",padding:4,gap:2},paymentChipCell:{width:15,height:11,borderRadius:2,backgroundColor:"#D3E0EF"},paymentVisa:{position:"absolute",right:22,top:25,fontSize:30,fontFamily:"GoogleSansFlex_900Black",fontStyle:"italic",color:"#FFFFFF",transform:[{rotate:"-90deg"}]},paymentBrand:{position:"absolute",left:24,bottom:28,fontSize:25,fontFamily:"GoogleSansFlex_400Regular",color:"#C5D6EA",transform:[{rotate:"-90deg"}]},paymentContactless:{position:"absolute",right:25,bottom:27,transform:[{rotate:"90deg"}]},welcomeBottom:{paddingHorizontal:24,paddingBottom:18,paddingTop:12,backgroundColor:"#EAF3FD"},welcomeDots:{flexDirection:"row",justifyContent:"center",gap:7,marginBottom:14},welcomeDot:{width:7,height:7,borderRadius:4,backgroundColor:"#B8C9DF"},welcomeDotActive:{width:22,backgroundColor:"#244B83"},welcomeNext:{height:56,borderRadius:18,backgroundColor:"#214D8D",alignItems:"center",justifyContent:"center",flexDirection:"row",gap:10,shadowColor:"#214D8D",shadowOpacity:0.16,shadowRadius:12,shadowOffset:{width:0,height:5},elevation:3},welcomeNextText:{fontSize:13,fontFamily:"GoogleSansFlex_700Bold",color:"#FFFFFF"}, onboarding:{flex:1,backgroundColor:"#EEF4F9"},onboardingTop:{flexDirection:"row",alignItems:"center",paddingHorizontal:25,paddingTop:8},onboardingProgress:{flex:1,flexDirection:"row",gap:5},onboardingLine:{height:2,flex:1,backgroundColor:"#C9D5E1"},onboardingLineActive:{backgroundColor:"#1C5AA4"},onboardingCount:{fontSize:10,fontFamily:"GoogleSansFlex_400Regular",color:"#52657A",marginLeft:8},onboardingBody:{alignItems:"center",paddingHorizontal:24,paddingTop:32,paddingBottom:20},onboardingTitle:{fontSize:31,lineHeight:37,fontFamily:"GoogleSansFlex_400Regular",color:"#101D35",textAlign:"center"},onboardingSub:{fontSize:10,lineHeight:16,fontFamily:"GoogleSansFlex_400Regular",color:"#76879B",textAlign:"center",marginTop:10},onboardingEyebrow:{marginTop:28,borderWidth:1,borderColor:"#D9E3EC",backgroundColor:"#F9FBFD",paddingHorizontal:10,paddingVertical:4,borderRadius:12},onboardingEyebrowText:{fontSize:7,fontFamily:"GoogleSansFlex_500Medium",color:"#77889B"},onboardingHeadline:{fontSize:16,fontFamily:"GoogleSansFlex_400Regular",color:"#1D2B42",marginTop:8},onboardingVisual:{width:"100%",minHeight:360,justifyContent:"center",alignItems:"center"},onboardingBottom:{flexDirection:"row",gap:10,paddingHorizontal:24,paddingBottom:18},skipButton:{flex:1,height:48,borderRadius:25,backgroundColor:"#D9E6F3",alignItems:"center",justifyContent:"center"},nextButton:{flex:1,height:48,borderRadius:25,backgroundColor:"#2C5D9D",alignItems:"center",justifyContent:"center"},skipText:{fontSize:13,fontFamily:"GoogleSansFlex_500Medium",color:"#17283D"},nextText:{fontSize:13,fontFamily:"GoogleSansFlex_600SemiBold",color:"#FFFFFF"},growthPanel:{width:"92%",backgroundColor:"#FFFFFF",borderRadius:22,padding:16,shadowOpacity:.08,shadowRadius:18,elevation:2},visualRow:{flexDirection:"row",justifyContent:"space-between"},visualLabel:{fontSize:8,fontFamily:"GoogleSansFlex_400Regular",color:"#73859A"},growthAmount:{fontSize:31,fontFamily:"GoogleSansFlex_400Regular",color:"#172033",marginTop:22},growthUp:{fontSize:8,fontFamily:"GoogleSansFlex_500Medium",color:"#2C7A5A"},chart:{height:95,marginTop:10,position:"relative",borderBottomWidth:1,borderBottomColor:"#E7EDF2"},chartBar:{position:"absolute",height:63,width:12,borderRadius:8,backgroundColor:"#2D609F",left:"51%",bottom:0},chartDot:{position:"absolute",width:9,height:9,borderRadius:5,backgroundColor:"#2D609F",left:"50.5%",top:21},day:{position:"relative",fontSize:7,fontFamily:"GoogleSansFlex_400Regular",color:"#718297",marginLeft:30,marginTop:72},metricRow:{flexDirection:"row",gap:8,marginTop:12},metric:{flex:1,backgroundColor:"#EEF4F9",borderRadius:14,padding:11},metricLabel:{fontSize:7,fontFamily:"GoogleSansFlex_400Regular",color:"#718297"},metricValue:{fontSize:12,fontFamily:"GoogleSansFlex_500Medium",color:"#172033",marginTop:7},metricPill:{fontSize:7,fontFamily:"GoogleSansFlex_500Medium",color:"#24734F",marginTop:4},walletVisual:{width:"94%"},walletCard:{backgroundColor:"#FFFFFF",borderRadius:25,padding:22,minHeight:235,shadowOpacity:.08,shadowRadius:18,elevation:2},walletChip:{flexDirection:"row",alignItems:"center",gap:8,alignSelf:"flex-start",backgroundColor:"#F6F8FA",borderRadius:18,paddingHorizontal:12,paddingVertical:7},flag:{fontSize:18},walletCurrency:{fontSize:11,fontFamily:"GoogleSansFlex_500Medium",color:"#172033"},visa:{position:"absolute",right:22,top:23,fontSize:22,fontFamily:"GoogleSansFlex_900Black",fontStyle:"italic",color:"#111827"},walletLabel:{fontSize:11,fontFamily:"GoogleSansFlex_400Regular",color:"#9AA7B5",marginTop:30},walletAmount:{fontSize:31,fontFamily:"GoogleSansFlex_400Regular",color:"#121B29",marginTop:7},walletMeta:{flexDirection:"row",justifyContent:"space-between",marginTop:35},walletMetaText:{fontSize:8,lineHeight:14,fontFamily:"GoogleSansFlex_400Regular",color:"#657589"},billsVisual:{width:"94%",height:250,justifyContent:"center",alignItems:"center"},billOrbit:{width:60,height:60,borderRadius:30,backgroundColor:"#FFFFFF",alignItems:"center",justifyContent:"center",shadowOpacity:.06,shadowRadius:10,elevation:2},billCard:{position:"absolute",bottom:20,left:0,right:0,height:64,borderRadius:18,backgroundColor:"#FFFFFF",padding:12,flexDirection:"row",alignItems:"center",gap:10},billLogo:{width:36,height:36,borderRadius:18,backgroundColor:"#24654B",alignItems:"center",justifyContent:"center"},billName:{fontSize:11,fontFamily:"GoogleSansFlex_600SemiBold",color:"#172033"},billSub:{fontSize:8,fontFamily:"GoogleSansFlex_400Regular",color:"#8793A0",marginTop:3},billPrice:{fontSize:12,fontFamily:"GoogleSansFlex_500Medium",color:"#172033"},cardVisual:{width:"94%",height:260,alignItems:"center",justifyContent:"center"},bankCard:{width:"82%",height:170,borderRadius:20,backgroundColor:"#5578A7",transform:[{rotate:"-6deg"}],padding:20,shadowOpacity:.12,shadowRadius:16,elevation:3},cardBrand:{alignSelf:"flex-end",fontSize:17,fontFamily:"GoogleSansFlex_900Black",fontStyle:"italic",color:"#FFFFFF"},cardChip:{width:38,height:27,borderRadius:7,backgroundColor:"#D8E0E8",marginTop:50},cardNumber:{fontSize:17,fontFamily:"GoogleSansFlex_500Medium",color:"#FFFFFF",marginTop:28},loading:{flex:1,backgroundColor:"#F5F8FC",alignItems:"center",justifyContent:"center"},splash:{flex:1,backgroundColor:"#F5F8FC",alignItems:"center",justifyContent:"center"},splashArcOne:{position:"absolute",width:280,height:280,borderRadius:140,borderWidth:24,borderColor:"#E6EEF8",left:-150,top:-40},splashArcTwo:{position:"absolute",width:230,height:230,borderRadius:115,borderWidth:18,borderColor:"#DDE9F6",right:-120,top:90},splashArcThree:{position:"absolute",width:170,height:170,borderRadius:85,borderWidth:14,borderColor:"#EEF4FA",left:-85,bottom:80},splashTagline:{fontSize:13,fontFamily:"GoogleSansFlex_500Medium",color:"#52657A",marginTop:8},splashBottom:{position:"absolute",bottom:42,alignItems:"center"},loaderRing:{width:34,height:34,borderRadius:17,borderWidth:3,borderColor:"#C9D9EA",borderTopColor:"#0B63E8",alignItems:"center",justifyContent:"center"},loaderGap:{width:16,height:16,borderRadius:8,backgroundColor:"#F5F8FC"},splashLoading:{fontSize:9,fontFamily:"GoogleSansFlex_400Regular",color:"#8A99AA",marginTop:8},
 auth:{flex:1,backgroundColor:"#EEF3F8"},authBody:{flexGrow:1,paddingHorizontal:25,paddingTop:10,paddingBottom:16,justifyContent:"center",overflow:"hidden"},loginGlowTop:{position:"absolute",top:-90,left:-90,width:330,height:390,borderRadius:180,backgroundColor:"#F7FAFD"},loginGlowBottom:{position:"absolute",bottom:-170,right:-120,width:390,height:400,borderRadius:200,backgroundColor:"#C5D4E6"},loginBrand:{alignItems:"center",justifyContent:"center",height:100,marginBottom:10},authDecorOne:{position:"absolute",width:220,height:220,borderRadius:110,borderWidth:34,borderColor:"#F0F5FD",left:-140,top:10},authDecorTwo:{position:"absolute",width:250,height:250,borderRadius:125,borderWidth:38,borderColor:"#F2F6FC",right:-160,bottom:-105},authDecorThree:{position:"absolute",width:140,height:140,borderRadius:70,borderWidth:24,borderColor:"#F5F8FD",left:-90,bottom:95},
 authTitle:{fontSize:29,lineHeight:36,fontFamily:"GoogleSansFlex_600SemiBold",color:"#243653",textAlign:"center",marginTop:0,letterSpacing:-0.5},authSub:{fontSize:12,lineHeight:19,fontFamily:"GoogleSansFlex_400Regular",color:"#718096",textAlign:"center",marginTop:8,marginBottom:24,paddingHorizontal:12},formArea:{width:"100%"},field:{marginBottom:12},label:{position:"absolute",width:1,height:1,opacity:0},inputWrap:{height:56,borderWidth:1,borderColor:"#FFFFFF",borderRadius:28,backgroundColor:"#FFFFFF",flexDirection:"row",alignItems:"center",paddingHorizontal:7,shadowColor:"#FFFFFF",shadowOpacity:.55,shadowRadius:5,shadowOffset:{width:0,height:2},elevation:1},inputIcon:{marginLeft:10},input:{flex:1,height:46,paddingHorizontal:9,fontSize:12,fontFamily:"GoogleSansFlex_400Regular",color:"#344D70"},inputWithIcon:{paddingLeft:5},trailing:{width:42,height:46,alignItems:"center",justifyContent:"center"},loginOptions:{flexDirection:"row",alignItems:"center",justifyContent:"space-between",marginTop:0,marginBottom:12},rememberRow:{flexDirection:"row",alignItems:"center",gap:7},rememberBox:{width:14,height:14,borderRadius:3,borderWidth:1.5,borderColor:"#617895",alignItems:"center",justifyContent:"center"},rememberBoxChecked:{backgroundColor:"#405D85",borderColor:"#405D85"},rememberText:{fontSize:10,fontFamily:"GoogleSansFlex_400Regular",color:"#455B79"},forgot:{alignSelf:"flex-end",marginTop:-3,marginBottom:8},forgotText:{fontSize:10,fontFamily:"GoogleSansFlex_500Medium",color:"#425D82",textDecorationLine:"underline"},button:{height:46,borderRadius:25,backgroundColor:"#405D85",alignItems:"center",justifyContent:"center",marginTop:1,shadowColor:"#3D5A82",shadowOpacity:.12,shadowRadius:7,shadowOffset:{width:0,height:3},elevation:2},buttonText:{fontSize:12,fontFamily:"GoogleSansFlex_600SemiBold",fontWeight:"600",color:"#FFFFFF"},orRow:{flexDirection:"row",alignItems:"center",marginVertical:12},orLine:{flex:1,height:1,backgroundColor:"#C8D2DE"},orText:{fontSize:11,fontFamily:"GoogleSansFlex_400Regular",color:"#718096",marginHorizontal:9},socialRow:{flexDirection:"row",gap:12},socialButton:{height:44,borderWidth:1,borderColor:"#FFFFFF",borderRadius:24,backgroundColor:"#E8EEF5CC",flexDirection:"row",alignItems:"center",justifyContent:"center",gap:10,marginBottom:9,shadowColor:"#FFFFFF",shadowOpacity:.35,shadowRadius:5,shadowOffset:{width:0,height:2},elevation:1},appleButton:{marginBottom:0},socialText:{fontSize:11,fontFamily:"GoogleSansFlex_500Medium",color:"#263D5D"},link:{alignItems:"center",paddingVertical:15},linkText:{fontSize:11,fontFamily:"GoogleSansFlex_600SemiBold",fontWeight:"600",color:"#263D5D"},footerPrompt:{fontSize:11,fontFamily:"GoogleSansFlex_400Regular",color:"#78879A"},sandbox:{textAlign:"center",fontSize:8,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",letterSpacing:1.1,color:"#9AA8BA",marginTop:1},
 registrationCard:{backgroundColor:"#F9FBFF",borderWidth:1,borderColor:"#D9E3F0",borderRadius:20,padding:20,marginBottom:12},registrationEyebrow:{fontSize:9,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",letterSpacing:1.2,color:"#3E765D"},registrationTitle:{fontSize:18,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#1E2C42",marginTop:7},registrationNumber:{fontSize:28,fontFamily:"GoogleSansFlex_900Black",fontWeight:"900",color:"#123B86",letterSpacing:.5,marginTop:9},registrationHint:{fontSize:10,fontFamily:"GoogleSansFlex_400Regular",color:"#7B8790",lineHeight:16,marginTop:8,marginBottom:10}
});
