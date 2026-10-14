import React,{useEffect,useMemo,useState} from "react";
import {ActivityIndicator,Alert,Image,KeyboardAvoidingView,Platform,Pressable,RefreshControl,ScrollView,Share,StyleSheet,View} from "react-native";
import {Ionicons} from "@expo/vector-icons";
import EpayLogo from "./EpayLogo";
import {Text,TextInput} from "./Typography";
import {StatusBar} from "expo-status-bar";
import * as ImagePicker from "expo-image-picker";
import AsyncStorage from "@react-native-async-storage/async-storage";
import QRCode from "react-native-qrcode-svg";
import {CameraView,useCameraPermissions} from "expo-camera";
import * as Print from "expo-print";
import * as Sharing from "expo-sharing";

type Wallet={walletNumber:string;availableBalance:number;currencyCode:string};
type Entry={transactionNumber:string;transactionType:string;status?:string;amount:number;currencyCode:string;direction:string;reference:string;description?:string;createdAt:string};
type Beneficiary={id:string;walletNumber:string;nickname:string;status:string;imageUrl?:string};
type Transfer={paymentNumber:string;transactionNumber:string;status:string;currencyCode:string;amount:number};
type FeeQuote={amount:number;fee:number;tax:number;total:number;currencyCode:string;channel:string;paymentMethod:string;policyCode:string};
type QrVoucher={voucherReference:string;amount:number;currencyCode:string;status:string;qrPayload:string;expiresAt:string;claimedAt?:string|null};
type Withdrawal={withdrawalReference:string;amount:number;currencyCode:string;status:string;qrPayload:string;createdAt:string;expiresAt:string;completedAt?:string|null};
type AgentWithdrawal={withdrawalReference:string;amount:number;currencyCode:string;status:string;createdAt:string;expiresAt:string};
type PaymentDetail={paymentNumber:string;transactionNumber:string;status:string;channel:string;paymentMethod:string;payerType:string;payeeType:string;amount:number;feeAmount:number;taxAmount:number;totalAmount:number;currencyCode:string;reference:string;description:string;createdAt:string;completedAt:string};
type NotificationItem={id:string;title:string;message:string;category:string;resourceType?:string|null;resourceId?:string|null;read:boolean;readAt?:string|null;createdAt:string};
type NotificationInbox={items:NotificationItem[];unreadCount:number};

const money=(n:number,c="USD")=>new Intl.NumberFormat("en-US",{style:"currency",currency:c}).format(Number(n)||0);

export default function ReferenceBankingUI({
 customer, wallet,entries,beneficiaries,busy,onSendMoney,onQuoteTransfer,onFundMoney,onSetPin,onLogout,onAddBeneficiary,onRemoveBeneficiary,onPaymentDetail,onGetFullStatement,onRefresh,onCreateQrVoucher,onClaimQrVoucher,onGetQrVouchers,onCancelQrVoucher,onCreateWithdrawal,onGetWithdrawals,onCancelWithdrawal,onGetAgentCashouts,onRedeemAgentCashout,notificationInbox,onGetNotifications,onMarkNotificationRead,onMarkAllNotificationsRead
}:{customer:{firstName:string;lastName:string;customerNumber:string}|null;wallet:Wallet|null;entries:Entry[];beneficiaries:Beneficiary[];busy:boolean;onRefresh:()=>Promise<void>;onSendMoney:(recipient:string,amount:number,reference:string,pin:string)=>Promise<Transfer|null>;onQuoteTransfer:(recipient:string,amount:number)=>Promise<FeeQuote|null>;onFundMoney:(amount:number)=>Promise<boolean|void>;onSetPin:(pin:string)=>Promise<boolean|void>;onLogout:()=>void;onAddBeneficiary:(walletNumber:string,nickname:string,pin:string)=>Promise<boolean|void>;onRemoveBeneficiary:(id:string,pin:string)=>Promise<boolean|void>;onPaymentDetail:(paymentNumber:string)=>Promise<PaymentDetail|null>;onGetFullStatement:()=>Promise<{entries:Entry[];availableBalance?:number;ledgerBalance?:number;currencyCode?:string}>;onCreateQrVoucher:(amount:number,password:string,transactionPin:string,expiresInMinutes:number)=>Promise<any>;onClaimQrVoucher:(voucherReference:string,password:string)=>Promise<any>;onGetQrVouchers:()=>Promise<QrVoucher[]>;onCancelQrVoucher:(reference:string)=>Promise<any>;onCreateWithdrawal:(amount:number,pin:string)=>Promise<Withdrawal>;onGetWithdrawals:()=>Promise<Withdrawal[]>;onCancelWithdrawal:(reference:string)=>Promise<Withdrawal>;onGetAgentCashouts:()=>Promise<AgentWithdrawal[]>;onRedeemAgentCashout:(reference:string,pin:string)=>Promise<Withdrawal>;notificationInbox:NotificationInbox;onGetNotifications:()=>Promise<NotificationInbox>;onMarkNotificationRead:(id:string)=>Promise<void>;onMarkAllNotificationsRead:()=>Promise<void>}){
 const [screen,setScreen]=useState<"home"|"send"|"transactions"|"profile"|"receipt"|"payment"|"entryReceipt">("home");
 const [selected,setSelected]=useState<Beneficiary|null>(null);
 const [amount,setAmount]=useState("");
 const [reference,setReference]=useState("");
 const [pin,setPin]=useState("");
 const [receipt,setReceipt]=useState<Transfer|null>(null);
 const [detail,setDetail]=useState<PaymentDetail|null>(null);
 const [selectedEntry,setSelectedEntry]=useState<Entry|null>(null);
 const [sheet,setSheet]=useState<"add"|"fund"|"pin"|"remove"|null>(null);
 const [beneficiaryWallet,setBeneficiaryWallet]=useState("");
 const [beneficiaryName,setBeneficiaryName]=useState("");
 const [sheetPin,setSheetPin]=useState("");
 const [fundAmount,setFundAmount]=useState("");
 const [servicePanel,setServicePanel]=useState<"receive"|"scan"|"voucherCreate"|"voucherClaim"|"airtime"|"data"|"bills"|"more"|"notifications"|"voucherHistory"|"withdrawal"|"agentCashout"|null>(null);
 const [scannedVoucher,setScannedVoucher]=useState("");
 const [scannedWithdrawal,setScannedWithdrawal]=useState("");
 const [refreshing,setRefreshing]=useState(false);
 const refreshData=async()=>{
  if(refreshing)return;
  setRefreshing(true);
  try{await onRefresh()}finally{setRefreshing(false)}
 };

 const sorted=useMemo(()=>beneficiaries.filter(b=>b.status==="ACTIVE"),[beneficiaries]);
 const numericAmount=Number(amount);
 const canContinue=!!selected&&Number.isFinite(numericAmount)&&numericAmount>0&&numericAmount<=(wallet?.availableBalance||0);

 const goHome=()=>{setScreen("home");setSelected(null);setAmount("");setReference("");setPin("");setReceipt(null);setDetail(null)};
 const submitPayment=async():Promise<Transfer|null>=>{
  if(!selected||!canContinue||pin.length<4)return null;
  const result=await onSendMoney(selected.walletNumber,numericAmount,reference.trim(),pin);
  if(result){setPin("")}
  return result;
 };
 const add=async()=>{
  if(!beneficiaryWallet.trim()||!beneficiaryName.trim()||sheetPin.length<4)return;
  const ok=await onAddBeneficiary(beneficiaryWallet.trim(),beneficiaryName.trim(),sheetPin);
  if(ok){setSheet(null);setBeneficiaryWallet("");setBeneficiaryName("");setSheetPin("")}
 };
 const remove=async(id:string)=>{
  const ok=await onRemoveBeneficiary(id,sheetPin);
  if(ok){setSheet(null);setSheetPin("");setSelected(null)}
 };
 const fund=async()=>{
  const n=Number(fundAmount);
  if(!Number.isFinite(n)||n<=0||n>10000){Alert.alert("Invalid amount","Enter an amount between $0.01 and $10,000.");return}
  const ok=await onFundMoney(n);
  if(ok){setSheet(null);setFundAmount("")}
 };
 const openDetail=async(paymentNumber:string)=>{
  const d=await onPaymentDetail(paymentNumber);
  if(d){setDetail(d);setScreen("payment")}
 };

 return <View style={s.root}><StatusBar style="dark"/>
  {screen==="home"&&<Home customer={customer} wallet={wallet} entries={entries} refreshing={refreshing} onRefresh={refreshData} onSend={()=>setScreen("send")} onFund={()=>{setFundAmount("100");setSheet("fund")}} onReceive={()=>setServicePanel("receive")} onService={(key)=>setServicePanel(key)} onTransactions={()=>setScreen("transactions")} unreadNotifications={notificationInbox.unreadCount}/>}
  {screen==="send"&&<SendFlow wallet={wallet} beneficiaries={sorted} selected={selected} setSelected={setSelected} amount={amount} setAmount={setAmount} reference={reference} setReference={setReference} pin={pin} setPin={setPin} canContinue={canContinue} busy={busy} onBack={goHome} onAdd={()=>setSheet("add")} onQuoteTransfer={onQuoteTransfer} onContinue={()=>setScreen("payment")} onSubmit={submitPayment} onRemove={(id)=>{setSelected(sorted.find(x=>x.id===id)||null);setSheet("remove")}}/>}
  {screen==="transactions"&&<Transactions entries={entries} beneficiaries={sorted} refreshing={refreshing} onRefresh={refreshData} onBack={goHome} onSend={()=>setScreen("send")} onGetQrVouchers={onGetQrVouchers} onOpenReceipt={(entry)=>{setSelectedEntry(entry);setScreen("entryReceipt")}}/>}
  {screen==="entryReceipt"&&selectedEntry&&<TransactionReceipt entry={selectedEntry} onBack={()=>setScreen("transactions")}/>}
  {screen==="profile"&&<Profile customer={customer} wallet={wallet} entries={entries} onGetFullStatement={onGetFullStatement} onBack={goHome} onLogout={onLogout} onSetPin={()=>setSheet("pin")}/>}
  {screen==="receipt"&&receipt&&<Receipt receipt={receipt} onHome={goHome} onDetails={()=>openDetail(receipt.paymentNumber)}/>}
  {screen==="payment"&&detail&&<PaymentDetailView detail={detail} onBack={()=>setScreen("receipt")}/>}
  {screen!=="send"&&screen!=="receipt"&&screen!=="payment"&&screen!=="entryReceipt"&&<Bottom tab={screen==="transactions"?"wallet":screen==="profile"?"profile":"home"} go={(x)=>{if(x==="home")setScreen("home");if(x==="wallet")setScreen("transactions");if(x==="profile")setScreen("profile");if(x==="pay")setScreen("send");if(x==="qr")setServicePanel("scan");if(x==="cards")setServicePanel("more")}}/>}
  {sheet==="add"&&<Sheet title="Add beneficiary" onClose={()=>{setSheet(null);setSheetPin("")}}><Text style={s.sheetHint}>Save another e-Pay wallet for faster, safer transfers.</Text><Field label="Wallet number" value={beneficiaryWallet} onChangeText={setBeneficiaryWallet} placeholder="EPY-..." autoCapitalize="characters"/><Field label="Nickname" value={beneficiaryName} onChangeText={setBeneficiaryName} placeholder="e.g. Family"/><Field label="Transaction PIN" value={sheetPin} onChangeText={setSheetPin} placeholder="••••" secure keyboardType="number-pad"/><Primary title="Save beneficiary" busy={busy} disabled={!beneficiaryWallet.trim()||!beneficiaryName.trim()||sheetPin.length<4} onPress={add}/></Sheet>}
  {sheet==="remove"&&<Sheet title="Remove beneficiary" onClose={()=>{setSheet(null);setSheetPin("")}}><Text style={s.sheetHint}>This will deactivate the saved beneficiary. Your transaction history is not changed.</Text><Field label="Transaction PIN" value={sheetPin} onChangeText={setSheetPin} placeholder="••••" secure keyboardType="number-pad"/><Primary title="Remove beneficiary" busy={busy} disabled={sheetPin.length<4} onPress={()=>selected&&remove(selected.id)}/></Sheet>}
  {sheet==="fund"&&<Sheet title="Add sandbox funds" onClose={()=>setSheet(null)}><Text style={s.sheetHint}>Controlled USD funding only. This does not move real money.</Text><Field label="Amount" value={fundAmount} onChangeText={setFundAmount} placeholder="100.00" keyboardType="decimal-pad"/><Primary title="Add funds" busy={busy} disabled={!fundAmount} onPress={fund}/></Sheet>}
  {sheet==="pin"&&<Sheet title="Set transaction PIN" onClose={()=>setSheet(null)}><Text style={s.sheetHint}>Use 4–6 digits. The PIN is required for wallet transfers and beneficiary changes.</Text><Field label="Transaction PIN" value={sheetPin} onChangeText={setSheetPin} placeholder="••••" secure keyboardType="number-pad"/><Primary title="Set PIN" busy={busy} disabled={sheetPin.length<4} onPress={async()=>{const ok=await onSetPin(sheetPin);if(ok){setSheet(null);setSheetPin("");}}}/></Sheet>}
  {servicePanel==="receive"&&<ReceiveQrSheet wallet={wallet} onClose={()=>setServicePanel(null)}/>}
  {servicePanel==="voucherCreate"&&<VoucherCreateSheet busy={busy} onClose={()=>setServicePanel(null)} onHistory={()=>setServicePanel("voucherHistory")} onCreate={onCreateQrVoucher}/>}
   {servicePanel==="voucherHistory"&&<VoucherHistorySheet busy={busy} onClose={()=>setServicePanel(null)} onLoad={onGetQrVouchers} onCancel={onCancelQrVoucher}/>}
  {servicePanel==="withdrawal"&&<WithdrawalSheet busy={busy} onClose={()=>setServicePanel(null)} onCreate={onCreateWithdrawal} onLoad={onGetWithdrawals} onCancel={onCancelWithdrawal}/>}
  {servicePanel==="agentCashout"&&<AgentCashoutSheet busy={busy} initialReference={scannedWithdrawal} onClose={()=>{setServicePanel(null);setScannedWithdrawal("")}} onScan={()=>setServicePanel("scan")} onLoad={onGetAgentCashouts} onRedeem={onRedeemAgentCashout}/>}
  {servicePanel==="voucherClaim"&&<VoucherClaimSheet busy={busy} initialReference={scannedVoucher} onClose={()=>{setServicePanel(null);setScannedVoucher("")}} onClaim={onClaimQrVoucher}/>}
  {servicePanel==="scan"&&<QrScannerSheet onClose={()=>setServicePanel(null)} onScanned={(data)=>{if(data.startsWith("epay://voucher/")){setScannedVoucher(data.slice("epay://voucher/".length));setServicePanel("voucherClaim");return}const withdrawalMatch=data.match(/^epay:\/\/withdrawal\/([A-Z0-9-]+)$/i);if(withdrawalMatch){setScannedWithdrawal(withdrawalMatch[1]);setServicePanel("agentCashout");return}const match=data.match(/^epay:\/\/receive\?wallet=([^&]+)/i);if(match){const walletNumber=decodeURIComponent(match[1]);setSelected({id:"qr:"+walletNumber,walletNumber,nickname:"e-Pay Customer",status:"ACTIVE"});setServicePanel(null);setScreen("send")}else Alert.alert("Unsupported QR","This QR code is not recognised.")}}/>}
  {servicePanel&&servicePanel!=="receive"&&servicePanel!=="scan"&&servicePanel!=="voucherCreate"&&servicePanel!=="voucherClaim"&&servicePanel!=="voucherHistory"&&servicePanel!=="withdrawal"&&servicePanel!=="agentCashout"&&<ServiceSheet kind={servicePanel} onClose={()=>setServicePanel(null)} onAgentCashout={()=>setServicePanel("agentCashout")} notificationInbox={notificationInbox} onGetNotifications={onGetNotifications} onMarkNotificationRead={onMarkNotificationRead} onMarkAllNotificationsRead={onMarkAllNotificationsRead}/>}
 </View>;
}

function Home({customer,wallet,entries,refreshing,onRefresh,onSend,onFund,onReceive,onService,onTransactions,unreadNotifications}:{customer:{firstName:string;lastName:string;customerNumber?:string}|null;wallet:Wallet|null;entries:Entry[];refreshing:boolean;onRefresh:()=>void;onSend:()=>void;onFund:()=>void;onReceive:()=>void;onService:(key:"airtime"|"data"|"bills"|"more"|"notifications"|"voucherCreate"|"voucherHistory"|"withdrawal")=>void;onTransactions:()=>void;unreadNotifications:number}){
 const [showBalance,setShowBalance]=useState(true);
 const [profileImage,setProfileImage]=useState("");
 const fallbackProfileImage="https://i.pravatar.cc/160?u="+encodeURIComponent(customer?.customerNumber||wallet?.walletNumber||"epay");
 useEffect(()=>{AsyncStorage.getItem("epay.profile.image").then(v=>{if(v)setProfileImage(v)}).catch(()=>{})},[]);
 return <View style={s.dashboardRoot}>
  <ScrollView showsVerticalScrollIndicator={false} contentContainerStyle={s.dashboardPage} refreshControl={<RefreshControl refreshing={refreshing} onRefresh={onRefresh} tintColor="#0B63E8" colors={["#0B63E8"]}/> }>
   <View style={s.dashboardHeader}>
    <View style={s.dashboardUser}>
     <Image source={{uri:profileImage||fallbackProfileImage}} style={s.dashboardAvatar}/>
     <View><Text style={s.dashboardWelcome}>Welcome back,</Text><Text style={s.dashboardName}>{customer?.firstName ? customer.firstName+" "+(customer.lastName||"") : "e-Pay Customer"}</Text></View>
    </View>
    <Pressable style={s.dashboardBell} onPress={()=>onService("notifications")} accessibilityRole="button" accessibilityLabel={"Notifications, "+unreadNotifications+" unread"}><Ionicons name="notifications-outline" size={23} color="#172033"/>{unreadNotifications>0&&<View style={s.dashboardDot}/>}</Pressable>
   </View>

   <Text style={s.accountTitle}>Account</Text>
   <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={s.accountScroller}>
    <View style={s.accountCard}>
     <View style={s.cardTop}><View style={s.currencyPill}><Text style={s.currencyEmoji}>🇺🇸</Text><Text style={s.currencyName}>US Dollar</Text></View><Text style={s.visaText}>VISA</Text></View>
     <Text style={s.balanceLabel}>Your balance</Text>
     <View style={s.balanceLine}><Text style={s.dashboardBalance}>{wallet?(showBalance?money(wallet.availableBalance,wallet.currencyCode):"••••••"): "—"}</Text><Pressable style={s.balanceEye} onPress={()=>setShowBalance(v=>!v)} accessibilityRole="button" accessibilityLabel={showBalance?"Hide balance":"Show balance"}><Ionicons name={showBalance?"eye-outline":"eye-off-outline"} size={22} color="#9AA7B5"/></Pressable></View>
     <View style={s.accountMeta}><View><Text style={s.metaLabel}>Account number</Text><Text style={s.metaValue}>{(wallet?.walletNumber||"Not available")}</Text></View><View><Text style={s.metaLabel}>Valid Thru</Text><Text style={s.metaValue}>05/28</Text></View></View>
    </View>
    <View style={[s.accountCard,s.secondaryAccountCard]}>
     <View style={s.cardTop}><View style={s.currencyPill}><Text style={s.currencyEmoji}>🇿🇼</Text><Text style={s.currencyName}>ZWG</Text></View><Text style={s.visaText}>e-PAY</Text></View>
     <Text style={s.balanceLabel}>Your balance</Text><Text style={s.dashboardBalance}>ZWG 0.00</Text>
     <View style={s.accountMeta}><View><Text style={s.metaLabel}>Account number</Text><Text style={s.metaValue}>{wallet?.walletNumber||"Not available"}</Text></View></View>
    </View>
   </ScrollView>

   <View style={s.dashboardActions}>
    <DashboardAction icon="phone-portrait-outline" title="Airtime" onPress={()=>onService("airtime")}/>
    <DashboardAction icon="wifi-outline" title="Data" onPress={()=>onService("data")}/>
    <DashboardAction icon="document-text-outline" title="Pay Bills" onPress={()=>onService("bills")}/>
    <DashboardAction icon="paper-plane-outline" title="Send Money" onPress={onSend}/>
    <DashboardAction icon="download-outline" title="Receive" onPress={onReceive}/>
    <DashboardAction icon="cash-outline" title="Cash-out" onPress={()=>onService("withdrawal")}/>
    <DashboardAction icon="time-outline" title="History" onPress={onTransactions}/>
    <DashboardAction icon="qr-code-outline" title="QR Voucher" onPress={()=>onService("voucherCreate")}/>
     <DashboardAction icon="albums-outline" title="Voucher History" onPress={()=>onService("voucherHistory")}/>
    <DashboardAction icon="ellipsis-horizontal" title="More" onPress={()=>onService("more")}/>
   </View>

   <View style={s.recentHead}><Text style={s.recentTitle}>Recent Transactions</Text><Pressable onPress={onTransactions}><Text style={s.seeAll}>See all</Text></Pressable></View>
   <View style={s.dashboardTxCard}>
    {entries.slice(0,5).map((x,i)=><DashboardTx key={x.transactionNumber+i} item={x}/>)} 
    {!entries.length&&<View style={s.dashboardEmpty}><Text style={s.dashboardEmptyText}>No transactions yet</Text><Text style={s.dashboardEmptyHint}>Your transactions will appear here.</Text></View>}
   </View>
   <Pressable style={s.dashboardFund} onPress={onFund}><Ionicons name="add-circle-outline" size={17} color="#2860A3"/><Text style={s.dashboardFundText}>Add sandbox funds</Text></Pressable>
   <Text style={s.dashboardSandbox}>SANDBOX · NO REAL MONEY MOVEMENT</Text>
  </ScrollView>
 </View>;
}
function ReceiveQrSheet({wallet,onClose}:{wallet:Wallet|null;onClose:()=>void}){
 const walletNumber=wallet?.walletNumber||"";
 const payload=walletNumber ? "epay://receive?wallet="+encodeURIComponent(walletNumber)+"&currency="+encodeURIComponent(wallet?.currencyCode||"USD") : "";
 return <View style={s.modalOverlay}>
  <View style={s.qrSheet}>
   <View style={s.modalHandle}/>
   <View style={s.qrHeader}><View><Text style={s.qrEyebrow}>RECEIVE MONEY</Text><Text style={s.qrTitle}>Your e-Pay QR</Text></View><Pressable style={s.modalClose} onPress={onClose}><Ionicons name="close" size={20} color="#52616D"/></Pressable></View>
   <Text style={s.qrHint}>Let someone scan this code to send money to your wallet.</Text>
   <View style={s.qrCard}>{payload?<QRCode value={payload} size={205} backgroundColor="#FFFFFF" color="#12233F"/>:<View style={s.qrUnavailable}><Ionicons name="wallet-outline" size={34} color="#8796A8"/><Text style={s.qrUnavailableText}>Wallet unavailable</Text></View>}</View>
   <Text style={s.qrWalletLabel}>e-Pay wallet number</Text>
   <Text style={s.qrWallet}>{walletNumber||"Not available"}</Text>
   <View style={s.qrSecure}><Ionicons name="shield-checkmark-outline" size={16} color="#2D7B59"/><Text style={s.qrSecureText}>Share only with the person paying you.</Text></View>
   <Pressable style={s.qrDone} onPress={onClose}><Text style={s.qrDoneText}>Done</Text></Pressable>
  </View>
 </View>;
}

function QrScannerSheet({onClose,onScanned}:{onClose:()=>void;onScanned:(data:string)=>void}){
 const [permission,requestPermission]=useCameraPermissions();
 const [locked,setLocked]=useState(false);
 const [scanError,setScanError]=useState("");
 const handleScan=(data:string)=>{
  if(locked)return;
  if(/^epay:\/\/voucher\/[A-Z0-9-]+$/i.test(data)||/^epay:\/\/withdrawal\/[A-Z0-9-]+$/i.test(data)){setLocked(true);onScanned(data);return}
  const match=data.match(/^epay:\/\/receive\?wallet=([^&]+)/i);
  if(!match){setScanError("Unsupported QR. Scan an e-Pay receive, voucher, or withdrawal code.");return}
  const walletNumber=decodeURIComponent(match[1]);
  if(!walletNumber){setScanError("The e-Pay wallet number is missing.");return}
  setLocked(true);onScanned(data);
 };
 if(!permission)return <View style={s.modalOverlay}><View style={s.scannerSheet}><View style={s.modalHandle}/><ActivityIndicator color="#0B63E8"/></View></View>;
 if(!permission.granted)return <View style={s.modalOverlay}><View style={s.scannerSheet}><View style={s.modalHandle}/><Text style={s.qrTitle}>Scan an e-Pay QR</Text><Text style={s.qrHint}>Camera access is required.</Text><Pressable style={s.qrDone} onPress={requestPermission}><Text style={s.qrDoneText}>Allow camera</Text></Pressable><Pressable style={s.scannerCancel} onPress={onClose}><Text style={s.scannerCancelText}>Cancel</Text></Pressable></View></View>;
 return <View style={s.scannerOverlay}><CameraView style={s.camera} facing="back" barcodeScannerSettings={{barcodeTypes:["qr"]}} onBarcodeScanned={({data})=>handleScan(data)}/><View style={s.scannerShade}><View style={s.scannerTop}><Text style={s.scannerTitle}>Scan e-Pay QR</Text><Pressable style={s.scannerClose} onPress={onClose}><Ionicons name="close" size={21} color="#FFFFFF"/></Pressable></View><View style={s.scanFrame}><View style={s.scanCornerTL}/><View style={s.scanCornerTR}/><View style={s.scanCornerBL}/><View style={s.scanCornerBR}/></View><Text style={s.scannerHint}>{scanError||"Position the e-Pay QR inside the frame"}</Text><View style={s.scannerBottom}><Ionicons name="shield-checkmark-outline" size={18} color="#FFFFFF"/><Text style={s.scannerBottomText}>e-Pay secure QR</Text></View></View></View>;
}

function AgentCashoutSheet({busy,initialReference,onClose,onScan,onLoad,onRedeem}:{busy:boolean;initialReference:string;onClose:()=>void;onScan:()=>void;onLoad:()=>Promise<AgentWithdrawal[]>;onRedeem:(reference:string,pin:string)=>Promise<Withdrawal>}){
 const [queue,setQueue]=useState<AgentWithdrawal[]|null>(null);
 const [selected,setSelected]=useState(initialReference);
 const [pin,setPin]=useState("");
 const [loading,setLoading]=useState(false);
 const [result,setResult]=useState<Withdrawal|null>(null);
 const load=async()=>{setLoading(true);try{setQueue(await onLoad())}catch(e:any){Alert.alert("Agent access unavailable",e.message||"This account may not be provisioned as an active cash-out agent.")}finally{setLoading(false)}};
 useEffect(()=>{void load()},[]);
 const redeem=async()=>{
  if(!selected.trim()){Alert.alert("Reference required","Scan a withdrawal QR or select a request from the queue.");return}
  if(!/^\\d{4,6}$/.test(pin)){Alert.alert("PIN required","Enter your 4–6 digit agent transaction PIN.");return}
  try{
   const r=await onRedeem(selected.trim(),pin);
   setResult(r);setPin("");
   setQueue((old)=>old?.filter(w=>w.withdrawalReference!==r.withdrawalReference)||old);
   if(r.status==="COMPLETED")Alert.alert("Sandbox redemption recorded","The request was marked complete in the sandbox. No real cash was disbursed.");
   else if(r.status==="EXPIRED")Alert.alert("Request expired","The customer’s reserved funds were returned.");
  }catch(e:any){Alert.alert("Redemption failed",e.message||"The request could not be redeemed.")}
 };
 return <View style={s.modalOverlay}><View style={[s.serviceSheet,{maxHeight:"90%"}]}><View style={s.modalHandle}/>
  <View style={s.qrHeader}><View><Text style={s.qrEyebrow}>AUTHORISED AGENT</Text><Text style={s.qrTitle}>Cash-out redemption</Text></View><Pressable style={s.modalClose} onPress={onClose}><Ionicons name="close" size={20} color="#52616D"/></Pressable></View>
  <View style={s.billNotice}><Ionicons name="shield-checkmark-outline" size={17} color="#2860A3"/><Text style={s.billNoticeText}>Sandbox only. Completing a request does not pay out physical cash.</Text></View>
  {result&&<View style={{padding:13,borderRadius:14,backgroundColor:"#EEF5FF",marginTop:12}}><Text style={s.billProviderName}>{result.withdrawalReference}</Text><Text style={s.billProviderSub}>{money(result.amount,result.currencyCode)} · {result.status.replaceAll("_"," ")}</Text></View>}
  <Text style={s.billFieldLabel}>Withdrawal reference</Text><TextInput value={selected} onChangeText={setSelected} placeholder="Scan QR or enter WDR reference" placeholderTextColor="#98A6B8" style={s.billInput} autoCapitalize="characters"/>
  <Text style={s.billFieldLabel}>Agent transaction PIN</Text><TextInput value={pin} onChangeText={setPin} placeholder="••••" placeholderTextColor="#98A6B8" style={s.billInput} keyboardType="number-pad" secureTextEntry maxLength={6}/>
  <Pressable style={[s.qrDone,(busy||!selected.trim()||!/^\\d{4,6}$/.test(pin))&&s.billDisabled]} disabled={busy||!selected.trim()||!/^\\d{4,6}$/.test(pin)} onPress={redeem}>{busy?<ActivityIndicator color="#FFFFFF"/>:<Text style={s.qrDoneText}>Verify PIN & Redeem</Text>}</Pressable>
  <View style={s.qrHeader}><Text style={s.qrWalletLabel}>Pending requests</Text><Pressable onPress={load}><Text style={s.billSeeAll}>Refresh</Text></Pressable></View>
  {loading?<ActivityIndicator size="large" color="#2860A3" style={{margin:18}}/>:queue?.length?<ScrollView style={{maxHeight:210}}>{queue.map(w=><Pressable key={w.withdrawalReference} onPress={()=>{setSelected(w.withdrawalReference);setResult(null)}} style={{padding:13,borderRadius:14,backgroundColor:selected===w.withdrawalReference?"#EAF3FF":"#FFFFFF",marginBottom:8,borderWidth:1,borderColor:selected===w.withdrawalReference?"#9CC5FF":"#E5EBF2"}}><Text style={s.billProviderName}>{money(w.amount,w.currencyCode)}</Text><Text style={s.billProviderSub}>{w.withdrawalReference}</Text><Text style={s.billProviderSub}>Expires {new Date(w.expiresAt).toLocaleString()}</Text></Pressable>)}</ScrollView>:<Text style={s.qrHint}>No pending requests, or this account is not provisioned as an active agent.</Text>}
  <Pressable style={s.scannerCancel} onPress={onClose}><Text style={s.scannerCancelText}>Close</Text></Pressable>
 </View></View>;
}

function VoucherCreateSheet({busy,onClose,onHistory,onCreate}:{busy:boolean;onClose:()=>void;onHistory:()=>void;onCreate:(amount:number,password:string,pin:string,expires:number)=>Promise<any>}){
 const [amount,setAmount]=useState(""); const [password,setPassword]=useState(""); const [confirm,setConfirm]=useState(""); const [pin,setPin]=useState(""); const [expiry,setExpiry]=useState("1440"); const [created,setCreated]=useState<any>(null); const [qrDataUrl,setQrDataUrl]=useState(""); const [pdfBusy,setPdfBusy]=useState(false);
 const captureQr=(node:any)=>{
  if(!node||qrDataUrl||!created?.qrPayload)return;
  try{
   node.toDataURL((raw:string)=>{
    if(typeof raw!=="string"||!raw.trim())return;
    const normalized=raw.startsWith("data:image/")?raw:"data:image/png;base64,"+raw.replace(/^data:[^,]*,/, "");
    if(/^data:image\/(png|jpeg|jpg|svg\+xml);base64,/i.test(normalized))setQrDataUrl(normalized);
   });
  }catch(e){console.warn("Voucher QR image capture failed",e)}
 };
 const escapeHtml=(value:unknown)=>String(value??"").replace(/&/g,"&amp;").replace(/</g,"&lt;").replace(/>/g,"&gt;").replace(/"/g,"&quot;").replace(/'/g,"&#39;");
 const exportVoucherPdf=async()=>{
  if(pdfBusy)return;
  if(!created){Alert.alert("Voucher unavailable","Create a voucher before exporting it.");return}
  if(!qrDataUrl){Alert.alert("Preparing voucher","The QR image is still being prepared. Please wait a moment and try again.");return}
  setPdfBusy(true);
  try{
   const safeQr=qrDataUrl.replace(/"/g,"&quot;");
   const html="<!doctype html><html><head><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><meta charset=\"utf-8\"><style>@page{margin:18mm}body{font-family:Arial,sans-serif;color:#172033;padding:12px;text-align:center}.brand{font-size:28px;font-weight:700;color:#0B4CCB}.sub{color:#718096;font-size:12px;margin-top:5px}.card{border:1px solid #E1E8F0;border-radius:18px;padding:22px;margin-top:24px}.qr{display:block;width:240px;height:240px;object-fit:contain;margin:12px auto}.ref{font-size:18px;font-weight:700;overflow-wrap:anywhere}.amount{font-size:27px;font-weight:700;margin:14px}.row{padding:10px;border-bottom:1px solid #E8EDF3;text-align:left}.label{color:#718096;font-size:11px}.value{float:right;font-weight:600;font-size:12px}.notice{font-size:11px;color:#53657B;line-height:1.5;margin-top:20px}.foot{font-size:10px;color:#8B98A8;margin-top:24px}</style></head><body><div class=\"brand\">e-Pay</div><div class=\"sub\">Password-protected QR voucher</div><div class=\"card\"><img class=\"qr\" alt=\"Voucher QR code\" src=\""+safeQr+"\"/><div class=\"ref\">"+escapeHtml(created.voucherReference)+"</div><div class=\"amount\">"+escapeHtml(money(created.amount,created.currencyCode))+"</div><div class=\"row\"><span class=\"label\">Status</span><span class=\"value\">"+escapeHtml(created.status||"ACTIVE")+"</span></div><div class=\"row\"><span class=\"label\">Expires</span><span class=\"value\">"+escapeHtml(new Date(created.expiresAt).toLocaleString())+"</span></div><div class=\"notice\">Keep this voucher secure. Share the voucher password with the recipient separately, through a different channel. This document does not contain the password.</div></div><div class=\"foot\">e-Pay · Keep your credentials private</div></body></html>";
   const file=await Print.printToFileAsync({html,base64:false});
   if(!file?.uri)throw new Error("The PDF file was not created.");
   if(await Sharing.isAvailableAsync())await Sharing.shareAsync(file.uri,{mimeType:"application/pdf",dialogTitle:"Share e-Pay voucher PDF"});else Alert.alert("Voucher PDF ready","PDF saved to "+file.uri);
  }catch(e:any){Alert.alert("PDF export failed",e?.message||"Unable to create voucher PDF.")}
  finally{setPdfBusy(false)}
 };
 const submit=async()=>{const n=Number(amount);if(!Number.isFinite(n)||n<=0){Alert.alert("Invalid amount","Enter a positive amount.");return}if(password.length<8||/^\d+$/.test(password)){Alert.alert("Password too weak","Use at least 8 characters, not digits only.");return}if(password!==confirm){Alert.alert("Passwords do not match","Confirm your voucher password.");return}if(pin.length<4){Alert.alert("PIN required","Enter your transaction PIN.");return}try{const result=await onCreate(n,password,pin,Number(expiry));setQrDataUrl("");setCreated(result)}catch(e:any){Alert.alert("Voucher creation failed",e.message||"Please try again.")}};
 return <View style={s.modalOverlay}><View style={s.serviceSheet}><View style={s.modalHandle}/><View style={s.qrHeader}><View><Text style={s.qrEyebrow}>PASSWORD-PROTECTED</Text><Text style={s.qrTitle}>{created?"Voucher ready":"Create QR voucher"}</Text></View><Pressable style={s.modalClose} onPress={onClose}><Ionicons name="close" size={20} color="#52616D"/></Pressable></View>
 {created?<><Text style={s.qrHint}>Share the QR with the recipient. Send the voucher password separately.</Text><View style={s.qrCard}><QRCode value={created.qrPayload} size={205} backgroundColor="#FFFFFF" color="#12233F" getRef={captureQr}/></View><Text style={s.qrWalletLabel}>Voucher reference</Text><Text style={s.qrWallet}>{created.voucherReference}</Text><Text style={s.qrHint}>{money(created.amount,created.currencyCode)} · Expires {new Date(created.expiresAt).toLocaleString()}</Text><Pressable style={s.qrDone} onPress={()=>Share.share({message:"e-Pay voucher "+created.voucherReference+" | "+money(created.amount,created.currencyCode)+" | QR: "+created.qrPayload+". Send the password separately."})}><Text style={s.qrDoneText}>Share Voucher</Text></Pressable><Pressable style={[s.scannerCancel,{marginTop:8,opacity:pdfBusy||!qrDataUrl?0.55:1}]} disabled={pdfBusy||!qrDataUrl} onPress={exportVoucherPdf}><Text style={s.scannerCancelText}>{pdfBusy?"Preparing PDF…":qrDataUrl?"Share / Save PDF":"Preparing QR for PDF…"}</Text></Pressable><Pressable style={s.scannerCancel} onPress={onClose}><Text style={s.scannerCancelText}>Done</Text></Pressable></>:<>
 <Text style={s.qrHint}>The amount is reserved from your wallet until claimed, cancelled or expired.</Text>
 <Pressable onPress={onHistory} style={{alignSelf:"flex-end",paddingVertical:8,paddingHorizontal:10}}><Text style={{fontSize:12,fontFamily:"GoogleSansFlex_600SemiBold",color:"#2860A3"}}>View voucher history →</Text></Pressable>
 <Field label="Amount (USD)" value={amount} onChangeText={setAmount} placeholder="25.00" keyboardType="decimal-pad"/>
 <Field label="Voucher password (8+ characters)" value={password} onChangeText={setPassword} placeholder="Create password" secure/>
 <Field label="Confirm password" value={confirm} onChangeText={setConfirm} placeholder="Re-enter password" secure/>
 <Field label="Transaction PIN" value={pin} onChangeText={setPin} placeholder="••••" secure keyboardType="number-pad"/>
 <Text style={s.billFieldLabel}>Voucher expiry</Text><View style={{flexDirection:"row",gap:8,marginTop:4}}>{[{label:"1 hour",value:"60"},{label:"24 hours",value:"1440"},{label:"7 days",value:"10080"}].map(o=><Pressable key={o.value} onPress={()=>setExpiry(o.value)} style={{flex:1,paddingVertical:11,borderRadius:12,alignItems:"center",backgroundColor:expiry===o.value?"#E5EEFF":"#FFFFFF",borderWidth:1,borderColor:expiry===o.value?"#2860A3":"#DCE4ED"}}><Text style={{fontSize:10,color:"#294C7D"}}>{o.label}</Text></Pressable>)}</View>
 <Pressable style={s.qrDone} disabled={!amount||!password||!confirm||pin.length<4||busy} onPress={submit}>{busy?<ActivityIndicator color="#FFFFFF"/>:<Text style={s.qrDoneText}>Create Protected Voucher</Text>}</Pressable></>}
 </View></View>;
}
function VoucherHistorySheet({busy,onClose,onLoad,onCancel}:{busy:boolean;onClose:()=>void;onLoad:()=>Promise<QrVoucher[]>;onCancel:(reference:string)=>Promise<any>}){
 const [items,setItems]=useState<QrVoucher[]>([]);
 const [loading,setLoading]=useState(true);
 const [selected,setSelected]=useState<QrVoucher|null>(null);
 const [qrDataUrl,setQrDataUrl]=useState("");
 const [pdfBusy,setPdfBusy]=useState(false);
 const load=async()=>{
  setLoading(true);
  try{setItems(await onLoad())}
  catch(e:any){Alert.alert("Voucher history",e.message||"Could not load vouchers")}
  finally{setLoading(false)}
 };
 useEffect(()=>{void load()},[]);
 const active=(v:QrVoucher)=>v.status==="ACTIVE"&&new Date(v.expiresAt).getTime()>Date.now();
 const canCancel=(v:QrVoucher)=>["ACTIVE","LOCKED"].includes(v.status)&&new Date(v.expiresAt).getTime()>Date.now();
 const captureHistoryQr=(node:any)=>{
  if(!node||!selected||qrDataUrl)return;
  try{node.toDataURL((raw:string)=>{if(typeof raw==="string"&&raw.trim()){const normalized=raw.startsWith("data:image/")?raw:"data:image/png;base64,"+raw.replace(/^data:[^,]*,/,"");if(/^data:image\/(png|jpeg|jpg);base64,/i.test(normalized))setQrDataUrl(normalized)}})}catch(e){console.warn("Voucher history QR capture failed",e)}
 };
 const escapePdf=(value:unknown)=>String(value??"").replace(/&/g,"&amp;").replace(/</g,"&lt;").replace(/>/g,"&gt;").replace(/"/g,"&quot;").replace(/'/g,"&#39;");
 const share=async(v:QrVoucher)=>{
  if(pdfBusy)return;
  if(!qrDataUrl){Alert.alert("Preparing voucher","The QR image is still being prepared. Wait a moment, then tap Share / Save PDF again.");return}
  setPdfBusy(true);
  try{
   const html="<!doctype html><html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'><style>@page{margin:18mm}body{font-family:Arial,sans-serif;color:#172033;padding:12px;text-align:center}.brand{font-size:28px;font-weight:700;color:#0B4CCB}.sub{color:#718096;font-size:12px;margin-top:5px}.card{border:1px solid #E1E8F0;border-radius:18px;padding:22px;margin-top:24px}.qr{display:block;width:240px;height:240px;object-fit:contain;margin:12px auto}.ref{font-size:18px;font-weight:700;overflow-wrap:anywhere}.amount{font-size:27px;font-weight:700;margin:14px}.row{padding:10px;border-bottom:1px solid #E8EDF3;text-align:left}.label{color:#718096;font-size:11px}.value{float:right;font-weight:600;font-size:12px}.notice{font-size:11px;color:#53657B;line-height:1.5;margin-top:20px}.foot{font-size:10px;color:#8B98A8;margin-top:24px}</style></head><body><div class='brand'>e-Pay</div><div class='sub'>Password-protected QR voucher</div><div class='card'><img class='qr' alt='Voucher QR code' src='"+qrDataUrl.replace(/'/g,"&#39;").replace(/"/g,"&quot;")+"'/><div class='ref'>"+escapePdf(v.voucherReference)+"</div><div class='amount'>"+escapePdf(money(v.amount,v.currencyCode))+"</div><div class='row'><span class='label'>Status</span><span class='value'>"+escapePdf(v.status)+"</span></div><div class='row'><span class='label'>Expires</span><span class='value'>"+escapePdf(new Date(v.expiresAt).toLocaleString())+"</span></div><div class='notice'>Keep this voucher secure. Send its password separately through a different channel. This PDF does not contain the password.</div></div><div class='foot'>e-Pay · Keep your credentials private</div></body></html>";
   const file=await Print.printToFileAsync({html,base64:false});
   if(!file?.uri)throw new Error("The PDF file was not created.");
   if(await Sharing.isAvailableAsync())await Sharing.shareAsync(file.uri,{mimeType:"application/pdf",dialogTitle:"Share e-Pay voucher PDF"});else Alert.alert("Voucher PDF ready","PDF saved to "+file.uri);
  }catch(e:any){Alert.alert("PDF export failed",e?.message||"Unable to create voucher PDF.")}
  finally{setPdfBusy(false)}
 };
 const cancelSelected=()=>{
  if(!selected||!canCancel(selected)||busy)return;
  Alert.alert("Cancel voucher?","The voucher will stop working and its reserved funds will be returned to your wallet.",[
   {text:"Keep voucher",style:"cancel"},
   {text:"Cancel voucher",style:"destructive",onPress:async()=>{
    try{
     const result=await onCancel(selected.voucherReference);
     const updated={...selected,...result,status:result?.status||"CANCELLED"};
     setSelected(updated);
     setItems(previous=>previous.map(item=>item.voucherReference===updated.voucherReference?updated:item));
     Alert.alert("Voucher cancelled","The voucher is no longer redeemable.");
    }catch(e:any){Alert.alert("Cancellation failed",e.message||"The voucher could not be cancelled.")}
   }}
  ]);
 };
 const historyContent=items.length===0
  ? <Text style={s.qrHint}>You have not created any QR vouchers yet.</Text>
  : items.map(v=><Pressable key={v.voucherReference} onPress={()=>{setSelected(v);setQrDataUrl("")}} style={{padding:15,borderRadius:18,backgroundColor:"#FFFFFF",marginBottom:9,flexDirection:"row",alignItems:"center",gap:12}}>
     <Ionicons name="qr-code-outline" size={27} color="#2860A3"/>
     <View style={{flex:1}}>
      <Text style={{fontSize:13,fontFamily:"GoogleSansFlex_600SemiBold",color:"#253750"}}>{money(v.amount,v.currencyCode)}</Text>
      <Text style={{fontSize:10,color:"#8996A3",marginTop:4}}>{v.voucherReference}</Text>
      <Text style={{fontSize:10,color:active(v)?"#29976B":"#8996A3",marginTop:3}}>{active(v)?"Active":v.status} · Expires {new Date(v.expiresAt).toLocaleDateString()}</Text>
     </View>
     <Ionicons name="chevron-forward" size={18} color="#8996A3"/>
    </Pressable>);
 const detailContent=selected?<ScrollView>
   <View style={s.qrCard}><QRCode value={selected.qrPayload} size={205} backgroundColor="#FFFFFF" color="#12233F" getRef={captureHistoryQr}/></View>
   <Text style={s.qrWalletLabel}>Voucher reference</Text>
   <Text style={s.qrWallet}>{selected.voucherReference}</Text>
   <Text style={s.qrHint}>{money(selected.amount,selected.currencyCode)} · {selected.status} · Expires {new Date(selected.expiresAt).toLocaleString()}</Text>
   {active(selected)&&<Pressable style={[s.qrDone,{opacity:pdfBusy?0.6:1}]} disabled={pdfBusy} onPress={()=>share(selected)}><Text style={s.qrDoneText}>{pdfBusy?"Preparing PDF…":qrDataUrl?"Share / Save Voucher PDF":"Preparing QR for PDF…"}</Text></Pressable>}{canCancel(selected)&&<Pressable style={[s.scannerCancel,{marginTop:8,opacity:busy?0.5:1}]} disabled={busy} onPress={cancelSelected}><Text style={[s.scannerCancelText,{color:"#B64242"}]}>{busy?"Cancelling…":"Cancel voucher & refund"}</Text></Pressable>}
   <Pressable style={s.scannerCancel} onPress={()=>setSelected(null)}><Text style={s.scannerCancelText}>Back to history</Text></Pressable>
  </ScrollView>:<ScrollView>{historyContent}</ScrollView>;
 return <View style={s.modalOverlay}>
  <View style={[s.serviceSheet,{maxHeight:"88%"}]}>
   <View style={s.modalHandle}/>
   <View style={s.qrHeader}>
    <View><Text style={s.qrEyebrow}>SAVED VOUCHERS</Text><Text style={s.qrTitle}>{selected?"Voucher QR":"My QR Vouchers"}</Text></View>
    <Pressable style={s.modalClose} onPress={()=>selected?setSelected(null):onClose()}><Ionicons name={selected?"arrow-back":"close"} size={20} color="#52616D"/></Pressable>
   </View>
   {loading?<ActivityIndicator size="large" color="#2860A3" style={{margin:28}}/>:detailContent}
   <Pressable style={s.scannerCancel} onPress={()=>selected?setSelected(null):onClose()}><Text style={s.scannerCancelText}>{selected?"Back":"Close"}</Text></Pressable>
  </View>
 </View>;
}
function VoucherClaimSheet({busy,initialReference,onClose,onClaim}:{busy:boolean;initialReference:string;onClose:()=>void;onClaim:(reference:string,password:string)=>Promise<any>}){
 const [reference,setReference]=useState(initialReference); const [password,setPassword]=useState(""); const [claimed,setClaimed]=useState<any>(null);
 const submit=async()=>{if(!reference.trim()||!password){Alert.alert("Details required","Enter voucher reference and password.");return}try{setClaimed(await onClaim(reference.trim(),password))}catch(e:any){Alert.alert("Voucher not claimed",e.message||"Check the password and try again.")}};
 return <View style={s.modalOverlay}><View style={s.serviceSheet}><View style={s.modalHandle}/><View style={s.qrHeader}><View><Text style={s.qrEyebrow}>RECEIVE MONEY</Text><Text style={s.qrTitle}>{claimed?"Voucher claimed":"Claim QR voucher"}</Text></View><Pressable style={s.modalClose} onPress={onClose}><Ionicons name="close" size={20} color="#52616D"/></Pressable></View>
 {claimed?<><View style={s.billSuccessIcon}><Ionicons name="checkmark" size={30} color="#FFFFFF"/></View><Text style={s.billSuccessTitle}>{money(claimed.amount,claimed.currencyCode)} received</Text><Text style={s.billSuccessSub}>Voucher status: {claimed.status}</Text><Pressable style={s.qrDone} onPress={onClose}><Text style={s.qrDoneText}>Done</Text></Pressable></>:<>
 <Text style={s.qrHint}>Enter the voucher password, not your e-Pay transaction PIN.</Text><Field label="Voucher reference" value={reference} onChangeText={setReference} placeholder="VCH-..." autoCapitalize="characters"/><Field label="Voucher password" value={password} onChangeText={setPassword} placeholder="Enter password" secure/>
 <Pressable style={s.qrDone} disabled={!reference.trim()||!password||busy} onPress={submit}>{busy?<ActivityIndicator color="#FFFFFF"/>:<Text style={s.qrDoneText}>Verify Password & Receive</Text>}</Pressable></>}</View></View>;
}
function WithdrawalSheet({busy,onClose,onCreate,onLoad,onCancel}:{busy:boolean;onClose:()=>void;onCreate:(amount:number,pin:string,agentCode:string)=>Promise<Withdrawal>;onLoad:()=>Promise<Withdrawal[]>;onCancel:(reference:string)=>Promise<Withdrawal>}){
 const [amount,setAmount]=useState("");
 const [agentCode,setAgentCode]=useState("");
 const [pin,setPin]=useState("");
 const [created,setCreated]=useState<Withdrawal|null>(null);
 const [history,setHistory]=useState<Withdrawal[]|null>(null);
 const [loading,setLoading]=useState(false);
 const submit=async()=>{
  const n=Number(amount);
  if(!Number.isFinite(n)||n<1||n>1000||Math.round(n*100)!==n*100){Alert.alert("Invalid amount","Enter an amount from $1.00 to $1,000.00.");return}
  if(!/^\d{4,6}$/.test(pin)){Alert.alert("PIN required","Enter your 4–6 digit transaction PIN.");return}
  try{setCreated(await onCreate(n,pin,agentCode));setPin("");}
  catch(e:any){Alert.alert("Withdrawal request failed",e.message||"Please try again.")}
 };
 const load=async()=>{setLoading(true);try{setHistory(await onLoad())}catch(e:any){Alert.alert("Withdrawal history",e.message||"Could not load requests")}finally{setLoading(false)}};
 const cancel=async(w:Withdrawal)=>{
  Alert.alert("Cancel withdrawal?","The reserved funds will be returned to your wallet.",[
   {text:"Keep request",style:"cancel"},
   {text:"Cancel request",style:"destructive",onPress:async()=>{try{const result=await onCancel(w.withdrawalReference);setCreated(result);if(history)setHistory(history.map(x=>x.withdrawalReference===result.withdrawalReference?result:x));Alert.alert("Withdrawal cancelled","Reserved funds have been returned to your wallet.");}catch(e:any){Alert.alert("Cancellation failed",e.message||"Unable to cancel this request.")}}}
  ]);
 };
 const pending=(w:Withdrawal)=>w.status==="PENDING_AGENT"&&new Date(w.expiresAt).getTime()>Date.now();
 return <View style={s.modalOverlay}><View style={[s.serviceSheet,{maxHeight:"88%"}]}><View style={s.modalHandle}/>
  <View style={s.qrHeader}><View><Text style={s.qrEyebrow}>CASH WITHDRAWAL</Text><Text style={s.qrTitle}>{history?"Withdrawal history":created?"Request created":"Request a withdrawal"}</Text></View><Pressable style={s.modalClose} onPress={onClose}><Ionicons name="close" size={20} color="#52616D"/></Pressable></View>
  {history?<ScrollView>
    {loading?<ActivityIndicator size="large" color="#2860A3" style={{margin:24}}/>:history.length?history.map(w=><Pressable key={w.withdrawalReference} onPress={()=>setCreated(w)} style={{padding:14,borderRadius:16,backgroundColor:"#FFFFFF",marginBottom:8}}><Text style={{fontSize:13,fontFamily:"GoogleSansFlex_600SemiBold",color:"#253750"}}>{money(w.amount,w.currencyCode)}</Text><Text style={{fontSize:10,color:"#8996A3",marginTop:4}}>{w.withdrawalReference}</Text><Text style={{fontSize:11,color:pending(w)?"#B7771B":"#52616D",marginTop:4}}>{w.status.replaceAll("_"," ")} · Expires {new Date(w.expiresAt).toLocaleString()}</Text></Pressable>):<Text style={s.qrHint}>No withdrawal requests yet.</Text>}
    <Pressable style={s.scannerCancel} onPress={()=>setHistory(null)}><Text style={s.scannerCancelText}>Back</Text></Pressable>
   </ScrollView>:created?<ScrollView>
    <Text style={s.qrHint}>Your funds are reserved. An authorised sandbox agent can redeem this request. Confirmation records a simulated payout only; no real cash is disbursed.</Text>
    <View style={s.qrCard}><QRCode value={created.qrPayload} size={205} backgroundColor="#FFFFFF" color="#12233F"/></View>
    <Pressable style={[s.scannerCancel,{backgroundColor:"#EAF2FC",marginTop:16,flexDirection:"row",gap:8}]} onPress={onScan}><Ionicons name="scan-outline" size={18} color="#2860A3"/><Text style={s.scannerCancelText}>Scan customer withdrawal QR</Text></Pressable><Text style={s.qrWalletLabel}>Withdrawal reference</Text><Text style={s.qrWallet}>{created.withdrawalReference}</Text>
    <Text style={s.qrHint}>{money(created.amount,created.currencyCode)} · {created.status.replaceAll("_"," ")} · Expires {new Date(created.expiresAt).toLocaleString()}</Text>
    {pending(created)&&<Pressable style={[s.scannerCancel,{marginTop:8}]} disabled={busy} onPress={()=>cancel(created)}><Text style={[s.scannerCancelText,{color:"#B64242"}]}>Cancel request & refund</Text></Pressable>}
    <Pressable style={s.qrDone} onPress={()=>{setCreated(null);setAmount("")}}><Text style={s.qrDoneText}>New request</Text></Pressable>
    <Pressable style={s.scannerCancel} onPress={()=>setCreated(null)}><Text style={s.scannerCancelText}>Back</Text></Pressable>
   </ScrollView>:<>
    <Text style={s.qrHint}>Enter the authorised agent code provided by the cash-out agent. e-Pay validates the code before reserving funds. Funds are reserved for up to 30 minutes. Sandbox only; no physical cash is paid out.</Text>
    <Field label="Agent / merchant code" value={agentCode} onChangeText={setAgentCode} placeholder="e.g. AGT-..." autoCapitalize="characters"/>
    <Field label="Amount (USD)" value={amount} onChangeText={setAmount} placeholder="20.00" keyboardType="decimal-pad"/>
    <Field label="Transaction PIN" value={pin} onChangeText={setPin} placeholder="••••" secure keyboardType="number-pad"/>
    <Pressable style={s.qrDone} disabled={busy||!amount||!agentCode.trim()||pin.length<4} onPress={submit}>{busy?<ActivityIndicator color="#FFFFFF"/>:<Text style={s.qrDoneText}>Create Withdrawal QR</Text>}</Pressable>
    <Pressable style={s.scannerCancel} onPress={load}><Text style={s.scannerCancelText}>View withdrawal history</Text></Pressable>
   </>}
 </View></View>;
}
function ServiceSheet({kind,onClose,onAgentCashout,notificationInbox,onGetNotifications,onMarkNotificationRead,onMarkAllNotificationsRead}:{kind:"airtime"|"data"|"bills"|"more"|"notifications";onClose:()=>void;onAgentCashout:()=>void;notificationInbox:NotificationInbox;onGetNotifications:()=>Promise<NotificationInbox>;onMarkNotificationRead:(id:string)=>Promise<void>;onMarkAllNotificationsRead:()=>Promise<void>}){
 const [billStage,setBillStage]=useState<"home"|"providers"|"account"|"confirm"|"success">("home");
 const [provider,setProvider]=useState<{name:string;subtitle:string;icon:string;category:string}|null>(null);
 const [query,setQuery]=useState("");
 const [account,setAccount]=useState("");
 const [billAmount,setBillAmount]=useState("39.99");
 const [search,setSearch]=useState("");
 const [notificationLoading,setNotificationLoading]=useState(false);
 const [mobileStage,setMobileStage]=useState<"network"|"recipient"|"options"|"review"|"result">("network");
 const [mobileNetwork,setMobileNetwork]=useState<"Econet"|"NetOne"|"Telecel"|null>(null);
 const [mobileNumber,setMobileNumber]=useState("");
 const [mobileAmount,setMobileAmount]=useState("1");
 const [mobileBundle,setMobileBundle]=useState("1GB / 1 day");

 useEffect(()=>{if(kind==="notifications"){setNotificationLoading(true);onGetNotifications().catch((e:any)=>Alert.alert("Notifications unavailable",e.message||"Could not load notifications.")).finally(()=>setNotificationLoading(false));}},[kind]);
 const providers=[
  {name:"City Electricity",subtitle:"Residential & Commercial Power",icon:"flash-outline",category:"Electricity"},
  {name:"National Power",subtitle:"Nationwide Electricity Provider",icon:"power-outline",category:"Electricity"},
  {name:"VoltConnect",subtitle:"Fast & Reliable Electricity",icon:"flash",category:"Electricity"},
  {name:"GreenVolt Electric",subtitle:"Renewable Energy Services",icon:"leaf-outline",category:"Electricity"},
  {name:"Nova Energy",subtitle:"Clean & Sustainable Power",icon:"sunny-outline",category:"Electricity"},
  {name:"Prime Electric",subtitle:"Residential Utility Provider",icon:"business-outline",category:"Electricity"},
  {name:"Metro Power Services",subtitle:"Urban Energy Distribution",icon:"home-outline",category:"Electricity"},
  {name:"ZINWA Water",subtitle:"Water utility payments",icon:"water-outline",category:"Water"},
  {name:"City Water",subtitle:"Municipal water services",icon:"water-outline",category:"Water"},
  {name:"DStv",subtitle:"TV subscription payments",icon:"tv-outline",category:"TV"},
  {name:"GOtv",subtitle:"Digital television",icon:"tv-outline",category:"TV"},
  {name:"TelOne",subtitle:"Internet and telephone",icon:"wifi-outline",category:"Internet"}
 ];
 const content={
  airtime:{icon:"phone-portrait-outline",eyebrow:"MOBILE SERVICES",title:"Airtime",text:"Choose a network, recipient and amount. Purchases remain disabled until a live provider is connected.",items:[]},
  data:{icon:"wifi-outline",eyebrow:"MOBILE SERVICES",title:"Data bundles",text:"Choose a network, recipient and bundle. Purchases remain disabled until a live provider is connected.",items:[]},
  bills:{icon:"document-text-outline",eyebrow:"PAYMENTS",title:"Pay Bills",text:"Choose a biller and enter your customer reference to prepare a payment.",items:["Choose your service provider","Enter your account or meter number","Review the amount before confirmation"]},
  more:{icon:"apps-outline",eyebrow:"e-PAY SERVICES",title:"More services",text:"Your additional e-Pay services are organised here.",items:["Cards and card controls","Merchant and QR payments","Statements and account tools"]},
  notifications:{icon:"notifications-outline",eyebrow:"ACCOUNT",title:"Notifications",text:"Your account activity and transaction updates.",items:[]}
 }[kind];
 const filtered=providers.filter(p=>(p.name+" "+p.category+" "+p.subtitle).toLowerCase().includes(search.toLowerCase()));
 const resetMobileService=()=>{setMobileStage("network");setMobileNetwork(null);setMobileNumber("");setMobileAmount("1");setMobileBundle("1GB / 1 day")};
 const validMobileNumber=/^(\+263|0)(71|73|77|78|79|74)\d{7}$/.test(mobileNumber.replace(/[\s()-]/g,""));
 const mobileValue=Number(mobileAmount);
 const validMobileAmount=Number.isFinite(mobileValue)&&mobileValue>=1&&mobileValue<=100;
 const mobileBundles=[{label:"300MB / 1 day",price:0.50},{label:"1GB / 1 day",price:1.00},{label:"2GB / 7 days",price:2.50},{label:"5GB / 30 days",price:5.00}];
 const selectedBundle=mobileBundles.find(b=>b.label===mobileBundle)||mobileBundles[1];
 const mobilePrice=kind==="airtime"?mobileValue:selectedBundle.price;
 const mobileNext=()=>{if(!mobileNetwork){Alert.alert("Choose network","Select a mobile network to continue.");return}if(mobileStage==="network"){setMobileStage("recipient");return}if(mobileStage==="recipient"){if(!validMobileNumber){Alert.alert("Check mobile number","Enter a valid Zimbabwean mobile number.");return}setMobileStage("options");return}if(mobileStage==="options"){if(kind==="airtime"&&(!validMobileAmount)){Alert.alert("Check amount","Enter airtime between $1 and $100.");return}setMobileStage("review");return}if(mobileStage==="review"){Alert.alert("Provider not connected","This service is in sandbox mode. No airtime or data has been purchased and your wallet has not been charged.");return}};
 const mobileBack=()=>setMobileStage(s=>s==="result"?"review":s==="review"?"options":s==="options"?"recipient":s==="recipient"?"network":"network");

 const moneyValue=Number(billAmount);
 const validAmount=Number.isFinite(moneyValue)&&moneyValue>0&&moneyValue<=10000;
 const header=(title:string,back?:()=>void)=><View style={s.serviceHeader}>{back&&<Pressable style={s.modalClose} onPress={back}><Ionicons name="chevron-back" size={20} color="#263D5D"/></Pressable>}<View style={s.serviceHeadText}><Text style={s.serviceEyebrow}>{kind==="bills"?"BILL PAYMENTS":content.eyebrow}</Text><Text style={s.serviceTitle}>{title}</Text></View><Pressable style={s.modalClose} onPress={onClose}><Ionicons name="close" size={20} color="#52616D"/></Pressable></View>;
 if((kind==="airtime"||kind==="data")&&mobileStage!=="result")return <View style={s.modalOverlay}><View style={s.serviceSheet}><View style={s.modalHandle}/>{header(kind==="airtime"?"Buy Airtime":"Buy Data Bundle",mobileStage!=="network"?mobileBack:undefined)}<View style={{flexDirection:"row",alignItems:"center",gap:7,backgroundColor:"#EAF2FC",padding:12,borderRadius:14,marginBottom:16}}><Ionicons name="information-circle-outline" size={19} color="#2860A3"/><Text style={{flex:1,fontSize:12,lineHeight:18,color:"#405D85"}}>Sandbox preview only. No mobile provider is connected and no money will be charged.</Text></View><View style={{flexDirection:"row",gap:6,marginBottom:18}}>{["Network","Recipient",kind==="airtime"?"Amount":"Bundle","Review"].map((label,i)=><View key={label} style={{flex:1,gap:5}}><View style={{height:4,borderRadius:4,backgroundColor:i<=["network","recipient","options","review"].indexOf(mobileStage)?"#1554C0":"#E2E8F0"}}/><Text style={{fontSize:10,color:"#718096",textAlign:"center"}}>{label}</Text></View>)}</View>{mobileStage==="network"?<><Text style={s.billFieldLabel}>Select mobile network</Text>{([{name:"Econet",icon:"radio-outline"},{name:"NetOne",icon:"cellular-outline"},{name:"Telecel",icon:"phone-portrait-outline"}] as const).map(n=><Pressable key={n.name} onPress={()=>setMobileNetwork(n.name)} style={[s.billProvider,mobileNetwork===n.name&&{borderColor:"#2860A3",backgroundColor:"#F0F6FF",borderWidth:1,borderRadius:14}]}><View style={s.billProviderIcon}><Ionicons name={n.icon as any} size={20} color="#2860A3"/></View><View style={s.serviceHeadText}><Text style={s.billProviderName}>{n.name}</Text><Text style={s.billProviderSub}>Zimbabwe mobile network</Text></View><Ionicons name={mobileNetwork===n.name?"checkmark-circle":"chevron-forward"} size={18} color="#2860A3"/></Pressable>)}</>:null}{mobileStage==="recipient"?<><Text style={s.billFieldLabel}>Recipient mobile number</Text><TextInput value={mobileNumber} onChangeText={setMobileNumber} placeholder="077 123 4567" placeholderTextColor="#98A6B8" style={s.billInput} keyboardType="phone-pad"/><Text style={s.billProviderSub}>Network: {mobileNetwork}. Check the number carefully before proceeding.</Text></>:null}{mobileStage==="options"?kind==="airtime"?<><Text style={s.billFieldLabel}>Airtime amount (USD)</Text><TextInput value={mobileAmount} onChangeText={setMobileAmount} placeholder="1.00" placeholderTextColor="#98A6B8" style={s.billInput} keyboardType="decimal-pad"/><View style={{flexDirection:"row",gap:8,marginTop:10}}>{["1","2","5","10"].map(v=><Pressable key={v} onPress={()=>setMobileAmount(v)} style={{flex:1,padding:12,borderRadius:12,alignItems:"center",backgroundColor:mobileAmount===v?"#EAF2FC":"#F5F7FA",borderWidth:1,borderColor:mobileAmount===v?"#2860A3":"#E5EAF0"}}><Text style={{fontWeight:"700",color:"#203754"}}>{"$"+v}</Text></Pressable>)}</View></>:<><Text style={s.billFieldLabel}>Available demo bundles</Text>{mobileBundles.map(b=><Pressable key={b.label} onPress={()=>setMobileBundle(b.label)} style={[s.billProvider,mobileBundle===b.label&&{borderColor:"#2860A3",backgroundColor:"#F0F6FF",borderWidth:1,borderRadius:14}]}><View style={s.billProviderIcon}><Ionicons name="wifi-outline" size={20} color="#2860A3"/></View><View style={s.serviceHeadText}><Text style={s.billProviderName}>{b.label}</Text><Text style={s.billProviderSub}>Demo bundle</Text></View><Text style={s.billProviderName}>{money(b.price)}</Text>{mobileBundle===b.label&&<Ionicons name="checkmark-circle" size={18} color="#2860A3"/>}</Pressable>)}</>:null}{mobileStage==="review"?<><View style={s.billSummary}><View style={s.billSummaryRow}><Text style={s.billSummaryLabel}>Service</Text><Text style={s.billSummaryValue}>{kind==="airtime"?"Airtime":"Data bundle"}</Text></View><View style={s.billSummaryRow}><Text style={s.billSummaryLabel}>Network</Text><Text style={s.billSummaryValue}>{mobileNetwork}</Text></View><View style={s.billSummaryRow}><Text style={s.billSummaryLabel}>Recipient</Text><Text style={s.billSummaryValue}>{mobileNumber}</Text></View><View style={s.billSummaryRow}><Text style={s.billSummaryLabel}>{kind==="airtime"?"Airtime amount":"Bundle"}</Text><Text style={s.billSummaryValue}>{kind==="airtime"?money(mobileValue):mobileBundle}</Text></View><View style={[s.billSummaryRow,s.billSummaryTotal]}><Text style={s.billSummaryLabel}>Total (preview)</Text><Text style={s.billSummaryValue}>{money(mobilePrice)}</Text></View></View><View style={s.billNotice}><Ionicons name="shield-checkmark-outline" size={17} color="#2860A3"/><Text style={s.billNoticeText}>No provider request will be sent. No wallet debit will occur.</Text></View></>:null}<Pressable style={[s.qrDone,{marginTop:18},mobileStage==="review"&&{backgroundColor:"#718096"}]} onPress={mobileStage==="review"?()=>Alert.alert("Sandbox only","Airtime/data provider integration is not configured. No purchase was made."):mobileNext} disabled={mobileStage==="options"&&kind==="airtime"&&!validMobileAmount}><Text style={s.qrDoneText}>{mobileStage==="review"?"Provider not connected":mobileStage==="network"?"Continue":mobileStage==="recipient"?"Continue":"Review purchase"}</Text></Pressable><Pressable style={s.scannerCancel} onPress={()=>{resetMobileService();onClose()}}><Text style={s.scannerCancelText}>Cancel</Text></Pressable></View></View>;
 if(kind==="notifications")return <View style={s.modalOverlay}><View style={s.serviceSheet}><View style={s.modalHandle}/>{header("Notifications")}<View style={{flexDirection:"row",alignItems:"center",justifyContent:"space-between",marginBottom:12}}><Text style={s.serviceText}>{notificationInbox.unreadCount} unread</Text><Pressable disabled={!notificationInbox.unreadCount} onPress={()=>onMarkAllNotificationsRead().catch((e:any)=>Alert.alert("Could not update notifications",e.message))}><Text style={[s.billSeeAll,!notificationInbox.unreadCount&&{opacity:0.4}]}>Mark all read</Text></Pressable></View>{notificationLoading?<ActivityIndicator size="large" color="#2860A3" style={{margin:24}}/>:notificationInbox.items.length?<ScrollView style={{maxHeight:440}} showsVerticalScrollIndicator={false}>{notificationInbox.items.map(item=><Pressable key={item.id} onPress={()=>{if(!item.read)onMarkNotificationRead(item.id).catch((e:any)=>Alert.alert("Could not update notification",e.message))}} style={{padding:14,marginBottom:9,borderRadius:16,backgroundColor:item.read?"#F5F8FC":"#EDF4FF",borderWidth:1,borderColor:item.read?"#E7EDF4":"#D6E5FA"}}><View style={{flexDirection:"row",alignItems:"flex-start",gap:10}}><View style={{width:36,height:36,borderRadius:12,backgroundColor:"#DCEBFF",alignItems:"center",justifyContent:"center"}}><Ionicons name={item.category==="SECURITY"?"shield-checkmark-outline":item.category==="WITHDRAWAL"?"cash-outline":"notifications-outline"} size={18} color="#24558D"/></View><View style={{flex:1}}><View style={{flexDirection:"row",alignItems:"center",gap:6}}><Text style={{fontSize:14,fontWeight:"700",color:"#172A43",flex:1}}>{item.title}</Text>{!item.read&&<View style={{width:7,height:7,borderRadius:4,backgroundColor:"#1769D2"}}/>}</View><Text style={{fontSize:13,color:"#586A80",lineHeight:19,marginTop:4}}>{item.message}</Text><Text style={{fontSize:11,color:"#8290A1",marginTop:8}}>{new Date(item.createdAt).toLocaleString()}</Text></View></View></Pressable>)}</ScrollView>:<View style={{alignItems:"center",paddingVertical:36,paddingHorizontal:18}}><View style={{width:62,height:62,borderRadius:22,backgroundColor:"#EAF2FC",alignItems:"center",justifyContent:"center",marginBottom:14}}><Ionicons name="notifications-outline" size={28} color="#426B9B"/></View><Text style={{fontSize:16,fontWeight:"700",color:"#203754"}}>You are all caught up</Text><Text style={{fontSize:13,color:"#7B8999",textAlign:"center",marginTop:6,lineHeight:19}}>Transaction confirmations and account updates will appear here.</Text></View>}<Pressable style={[s.qrDone,{marginTop:14}]} onPress={onClose}><Text style={s.qrDoneText}>Done</Text></Pressable></View></View>;
  if(kind==="bills"&&billStage==="providers")return <View style={s.modalOverlay}><View style={s.serviceSheet}><View style={s.modalHandle}/>{header("Select Provider",()=>setBillStage("home"))}<View style={s.billSearch}><Ionicons name="search-outline" size={18} color="#7B8999"/><TextInput style={s.billSearchInput} value={search} onChangeText={setSearch} placeholder="Search provider" placeholderTextColor="#93A0AE"/></View><ScrollView style={s.billProviderList} showsVerticalScrollIndicator={false}>{filtered.map(p=><Pressable key={p.name} style={s.billProvider} onPress={()=>{setProvider(p);setBillStage("account")}}><View style={s.billProviderIcon}><Ionicons name={p.icon as any} size={19} color={p.category==="Water"?"#2786C7":p.category==="TV"?"#6D65BD":"#D28B26"}/></View><View style={s.serviceHeadText}><Text style={s.billProviderName}>{p.name}</Text><Text style={s.billProviderSub}>{p.subtitle}</Text></View><Ionicons name="chevron-forward" size={17} color="#667A93"/></Pressable>)}</ScrollView></View></View>;
 if(kind==="bills"&&billStage==="account"&&provider)return <View style={s.modalOverlay}><View style={s.serviceSheet}><View style={s.modalHandle}/>{header(provider.name,()=>setBillStage("providers"))}<View style={s.billSelectedProvider}><View style={s.billProviderIcon}><Ionicons name={provider.icon as any} size={20} color="#D28B26"/></View><View style={s.serviceHeadText}><Text style={s.billProviderName}>{provider.name}</Text><Text style={s.billProviderSub}>{provider.category} payment</Text></View></View><Text style={s.billFieldLabel}>Customer / meter / account number</Text><TextInput value={account} onChangeText={setAccount} placeholder="Enter customer reference" placeholderTextColor="#98A6B8" style={s.billInput} autoCapitalize="characters"/><Text style={s.billFieldLabel}>Payment amount (USD)</Text><TextInput value={billAmount} onChangeText={setBillAmount} placeholder="39.99" placeholderTextColor="#98A6B8" keyboardType="decimal-pad" style={s.billInput}/><View style={s.billNotice}><Ionicons name="information-circle-outline" size={17} color="#2860A3"/><Text style={s.billNoticeText}>Demo flow only. No biller or real payment will be charged.</Text></View><Pressable style={[s.qrDone,(!account.trim()||!validAmount)&&s.billDisabled]} disabled={!account.trim()||!validAmount} onPress={()=>setBillStage("confirm")}><Text style={s.qrDoneText}>Review Payment</Text></Pressable></View></View>;
 if(kind==="bills"&&billStage==="confirm"&&provider)return <View style={s.modalOverlay}><View style={s.serviceSheet}><View style={s.modalHandle}/>{header("Payment Confirmation",()=>setBillStage("account"))}<View style={s.billConfirmProvider}><View style={s.billProviderIcon}><Ionicons name={provider.icon as any} size={20} color="#D28B26"/></View><View style={s.serviceHeadText}><Text style={s.billProviderName}>{provider.name}</Text><Text style={s.billProviderSub}>Account: {account}</Text></View></View><View style={s.billSummary}><View style={s.billSummaryRow}><Text style={s.billSummaryLabel}>Provider</Text><Text style={s.billSummaryValue}>{provider.name}</Text></View><View style={s.billSummaryRow}><Text style={s.billSummaryLabel}>Customer reference</Text><Text style={s.billSummaryValue}>{account}</Text></View><View style={s.billSummaryRow}><Text style={s.billSummaryLabel}>Amount</Text><Text style={s.billSummaryValue}>{money(moneyValue,"USD")}</Text></View><View style={s.billSummaryRow}><Text style={s.billSummaryLabel}>Transfer fee</Text><Text style={s.billSummaryValue}>{money(0,"USD")}</Text></View><View style={[s.billSummaryRow,s.billSummaryTotal]}><Text style={s.billSummaryLabel}>Total amount</Text><Text style={s.billSummaryValue}>{money(moneyValue,"USD")}</Text></View></View><View style={s.billNotice}><Ionicons name="shield-checkmark-outline" size={17} color="#2860A3"/><Text style={s.billNoticeText}>Sandbox preview — confirmation does not send money to the provider.</Text></View><Pressable style={s.qrDone} onPress={()=>setBillStage("success")}><Text style={s.qrDoneText}>Confirm Demo Payment</Text></Pressable></View></View>;
 if(kind==="bills"&&billStage==="success"&&provider)return <View style={s.modalOverlay}><View style={s.serviceSheet}><View style={s.modalHandle}/><View style={s.billSuccessIcon}><Ionicons name="checkmark" size={30} color="#FFFFFF"/></View><Text style={s.billSuccessTitle}>Payment Preview Complete</Text><Text style={s.billSuccessSub}>This was a demonstration only. No money was moved and no bill was paid.</Text><View style={s.billSummary}><View style={s.billSummaryRow}><Text style={s.billSummaryLabel}>Provider</Text><Text style={s.billSummaryValue}>{provider.name}</Text></View><View style={s.billSummaryRow}><Text style={s.billSummaryLabel}>Reference</Text><Text style={s.billSummaryValue}>{account}</Text></View><View style={s.billSummaryRow}><Text style={s.billSummaryLabel}>Amount</Text><Text style={s.billSummaryValue}>{money(moneyValue,"USD")}</Text></View><View style={s.billSummaryRow}><Text style={s.billSummaryLabel}>Status</Text><Text style={[s.billSummaryValue,{color:"#B7791F"}]}>Demo only</Text></View></View><Pressable style={s.qrDone} onPress={()=>{setBillStage("home");setProvider(null);setAccount("");setBillAmount("39.99");setSearch("")}}><Text style={s.qrDoneText}>Pay Another Bill</Text></Pressable><Pressable style={s.scannerCancel} onPress={onClose}><Text style={s.scannerCancelText}>Done</Text></Pressable></View></View>;
 return <View style={s.modalOverlay}><View style={s.serviceSheet}><View style={s.modalHandle}/>{header(content.title)}<Text style={s.serviceText}>{content.text}</Text>{kind==="bills"?<><View style={s.billQuickGrid}>{["Electricity","Internet","Water","TV"].map((item,i)=><Pressable key={item} style={s.billQuick} onPress={()=>{setSearch(item==="Internet"?"Internet":item);setBillStage("providers")}}><View style={s.billQuickIcon}><Ionicons name={(["flash-outline","wifi-outline","water-outline","tv-outline"][i]) as any} size={21} color="#405D85"/></View><Text style={s.billQuickText}>{item}</Text></Pressable>)}</View><View style={s.billUpcomingHead}><Text style={s.billUpcomingTitle}>Popular providers</Text><Pressable onPress={()=>setBillStage("providers")}><Text style={s.billSeeAll}>See All</Text></Pressable></View>{providers.slice(0,3).map(p=><Pressable key={p.name} style={s.billProvider} onPress={()=>{setProvider(p);setBillStage("account")}}><View style={s.billProviderIcon}><Ionicons name={p.icon as any} size={18} color="#D28B26"/></View><View style={s.serviceHeadText}><Text style={s.billProviderName}>{p.name}</Text><Text style={s.billProviderSub}>{p.subtitle}</Text></View><Ionicons name="chevron-forward" size={17} color="#667A93"/></Pressable>)}<Pressable style={s.qrDone} onPress={()=>setBillStage("providers")}><Text style={s.qrDoneText}>Choose Provider</Text></Pressable></>:<><View style={s.serviceList}>{content.items.map((item,i)=><View key={item} style={s.serviceItem}><View style={s.serviceNumber}><Text style={s.serviceNumberText}>{i+1}</Text></View><Text style={s.serviceItemText}>{item}</Text><Ionicons name="chevron-forward" size={16} color="#A1AAB5"/></View>)}</View><View style={s.serviceStatus}><View style={s.statusDot}/><Text style={s.serviceStatusText}>Service connection in progress</Text></View>{kind==="more"&&<Pressable style={[s.qrDone,{marginTop:10,backgroundColor:"#173E76"}]} onPress={onAgentCashout}><Text style={s.qrDoneText}>Authorised Agent Cash-out Queue</Text></Pressable>}<Pressable style={s.qrDone} onPress={onClose}><Text style={s.qrDoneText}>Close</Text></Pressable></>}</View></View>;
}

function DashboardAction({icon,title,onPress}:{icon:any;title:string;onPress:()=>void}){return <Pressable style={s.dashboardAction} onPress={onPress}><View style={s.actionCircle}><Ionicons name={icon} size={21} color="#173E76"/></View><Text style={s.actionTitle}>{title}</Text></Pressable>}
function DashboardTx({item}:{item:Entry}){return <View style={s.dashboardTx}><View style={s.txLogo}><Ionicons name={item.direction==="DEBIT"?"arrow-up-outline":"arrow-down-outline"} size={17} color="#FFFFFF"/></View><View style={s.txMain}><Text style={s.txTitle}>{item.reference||item.transactionType||"Transaction"}</Text><Text style={s.txSub}>{item.description||item.transactionType||"e-Pay"}</Text></View><View style={s.txRight}><Text style={s.dashboardTxAmount}>{item.direction==="DEBIT"?"-":"+"}{money(item.amount,item.currencyCode)}</Text><Text style={s.dashboardTxDate}>{new Date(item.createdAt).toLocaleDateString("en-US",{month:"short",day:"2-digit",year:"numeric"})}</Text></View></View>}


function SendFlow({wallet,beneficiaries,selected,setSelected,amount,setAmount,reference,setReference,pin,setPin,canContinue,busy,onBack,onAdd,onContinue,onSubmit,onRemove,onQuoteTransfer}:{wallet:Wallet|null;beneficiaries:Beneficiary[];selected:Beneficiary|null;setSelected:(b:Beneficiary)=>void;amount:string;setAmount:(v:string)=>void;reference:string;setReference:(v:string)=>void;pin:string;setPin:(v:string)=>void;canContinue:boolean;busy:boolean;onBack:()=>void;onAdd:()=>void;onContinue:()=>void;onSubmit:()=>Promise<Transfer|null>;onQuoteTransfer:(recipient:string,amount:number)=>Promise<FeeQuote|null>;onRemove:(id:string)=>void}){
 const [stage,setStage]=useState<"select"|"amount"|"review"|"status">("select");
 const [confirmed,setConfirmed]=useState(true);
 const [pinOpen,setPinOpen]=useState(false);
 const [result,setResult]=useState<Transfer|null>(null);
 const [feeQuote,setFeeQuote]=useState<FeeQuote|null>(null);
 const [quoting,setQuoting]=useState(false);
 const imageUrl=selected?.imageUrl||"https://i.pravatar.cc/160?u="+encodeURIComponent(selected?.walletNumber||selected?.nickname||"epay");
 const amountValue=Number(amount);
 const maskedRecipient=selected?maskWallet(selected.walletNumber):"";
 const maskedFrom=maskWallet(wallet?.walletNumber||"");
 const submit=async()=>{
  if(pin.length<4){setPinOpen(true);return}
  const transfer=await onSubmit();
  if(transfer){setResult(transfer);setPinOpen(false);setStage("status")}
 };
 if(stage==="status"&&result&&selected)return <TransferStatus result={result} selected={selected} wallet={wallet} onHome={onBack}/>;
 if(stage==="review"&&selected)return <View style={s.transactionScreen}>
  <ScrollView contentContainerStyle={s.transactionPage} showsVerticalScrollIndicator={false}>
   <PageHead title="Review Transfer" onBack={()=>setStage("amount")}/>
   <View style={s.stepHead}><Text style={s.stepLabel}>Review</Text><Text style={s.stepCount}>Step 2 of 3</Text></View>
   <View style={s.stepProgress}><View style={s.stepProgressFull}/></View>
   <Text style={s.totalLabel}>Total Amount</Text>
   <Text style={s.totalAmount}>{money(feeQuote?.total??amountValue, wallet?.currencyCode||"USD").replace("$","")}</Text>
   <View style={s.reviewAccountCard}>
    <View style={s.accountRow}><View style={s.accountIcon}><Ionicons name="wallet-outline" size={21} color="#078EA0"/></View><View style={s.accountMain}><Text style={s.accountMuted}>From</Text><Text style={s.accountName}>Personal Account</Text><Text style={s.accountNumber}>{maskedFrom}</Text></View><Ionicons name="create-outline" size={16} color="#5C6970"/></View>
    <View style={s.accountDivider}><View style={s.downCircle}><Ionicons name="arrow-down" size={13} color="#68757D"/></View></View>
    <View style={s.accountRow}><Image source={{uri:imageUrl}} style={s.reviewRecipientImage}/><View style={s.accountMain}><Text style={s.accountMuted}>To</Text><Text style={s.accountName}>{selected.nickname||"e-Pay Customer"}</Text><Text style={s.accountNumber}>e-Pay {maskedRecipient}</Text></View><Ionicons name="create-outline" size={16} color="#5C6970"/></View>
   </View>
   <View style={s.reviewDetailsCard}><Line a="Transfer Amount" b={money(feeQuote?.amount??amountValue, wallet?.currencyCode||"USD")}/><Line a="Transaction Fee" b={money(feeQuote?.fee??0, wallet?.currencyCode||"USD")}/><Line a="Tax" b={money(feeQuote?.tax??0, wallet?.currencyCode||"USD")}/><Line a="Total" b={money(feeQuote?.total??amountValue, wallet?.currencyCode||"USD")} strong/><Line a="Delivery Speed" b="Instant"/><Line a="Note" b={reference.trim()||"Personal Gift"}/></View>
   <Pressable style={s.confirmCheckRow} onPress={()=>setConfirmed(!confirmed)}><View style={[s.confirmCheck,confirmed&&s.confirmCheckOn]}>{confirmed&&<Ionicons name="checkmark" size={13} color="#FFFFFF"/>}</View><Text style={s.confirmCheckText}>I confirm all details are correct and authorize this transfer</Text></Pressable>
   <Primary title={"Confirm & Send "+money(amountValue, wallet?.currencyCode||"USD")+"  →"} busy={busy} disabled={!confirmed||amountValue<=0||!feeQuote} onPress={submit}/>
  </ScrollView>
  {pinOpen&&<Sheet title="Authorize Transfer" onClose={()=>setPinOpen(false)}><Text style={s.sheetHint}>Enter your transaction PIN to authorize this transfer.</Text><Field label="Transaction PIN" value={pin} onChangeText={setPin} placeholder="••••" secure keyboardType="number-pad" maxLength={6}/><Primary title="Authorize & Send" busy={busy} disabled={pin.length<4} onPress={submit}/></Sheet>}
 </View>;
 return <ScrollView showsVerticalScrollIndicator={false} contentContainerStyle={s.sendPage}>
  <PageHead title="Amount" onBack={stage==="select"?onBack:()=>setStage("select")}/>
  {stage==="select"&&<>
   <View style={s.stepHead}><Text style={s.stepLabel}>Select Recipient</Text><Text style={s.stepCount}>Step 1 of 3</Text></View><View style={s.stepProgress}><View style={s.stepProgressSelect}/></View>
   <Text style={s.section}>Recipient</Text>
   <View style={s.recipientInputCard}><Ionicons name="person-outline" size={19} color="#73839A"/><View style={s.recipientInputMain}><Text style={s.recipientInputLabel}>{selected?.nickname||"Saved e-Pay recipient"}</Text><Text style={s.recipientInputValue}>{selected?.walletNumber||"Select a recipient below"}</Text></View><View style={s.scanBox}><Ionicons name="scan-outline" size={20} color="#173D82"/></View></View>
   <View style={s.sectionHeadSend}><Text style={s.section}>Saved recipients</Text><Pressable onPress={onAdd}><Text style={s.see}>Add new</Text></Pressable></View>
   <View style={s.recipientCard}>{beneficiaries.map(b=><Pressable key={b.id} style={[s.beneficiary,selected?.id===b.id&&s.beneficiaryActive]} onPress={()=>setSelected(b)}><Avatar initials={initials(b.nickname)}/><View style={s.benMain}><Text style={s.benName}>{b.nickname}</Text><Text style={s.benWallet}>{b.walletNumber}</Text></View>{selected?.id===b.id&&<Ionicons name="checkmark-circle" size={21} color="#0B63E8"/>}<Pressable style={s.benRemove} onPress={(e)=>{e.stopPropagation();onRemove(b.id)}}><Ionicons name="ellipsis-horizontal" size={17} color="#8A959D"/></Pressable></Pressable>)}{!beneficiaries.length&&<Text style={s.emptySmall}>No saved beneficiaries yet. Add one to send money.</Text>}</View>
   <Primary title="Continue" busy={busy} disabled={!selected} onPress={()=>setStage("amount")}/>
  </>}
  {stage==="amount"&&<>
   <View style={s.stepHead}><Text style={s.stepLabel}>Enter Amount</Text><Text style={s.stepCount}>Step 2 of 3</Text></View><View style={s.stepProgress}><View style={s.stepProgressTwo}/></View>
   {selected&&<RecipientProfile beneficiary={selected}/>}
   <View style={s.amountEntry}>
    <TextInput style={s.amountInputLarge} value={amount} onChangeText={(v)=>setAmount(v.replace(/[^0-9.]/g,""))} placeholder="250" placeholderTextColor="#D4DDE1" keyboardType="decimal-pad" returnKeyType="done" maxLength={10}/>
   </View>
   <Text style={s.available}>Available Balance: {wallet?money(wallet.availableBalance,wallet.currencyCode):"—"}</Text>
   <View style={s.amountChips}>{["50","100","250","500"].map(v=><Pressable key={v} style={s.amountChip} onPress={()=>setAmount(v)}><Text style={s.amountChipText}>{"$"+v}</Text></Pressable>)}</View>
   <Text style={s.transferSpeedTitle}>Transfer Speed</Text><View style={s.speedRow}><View style={[s.speedCard,s.speedActive]}><Ionicons name="flash-outline" size={19} color="#16252D"/><View><Text style={s.speedName}>Instant</Text><Text style={s.speedSub}>Arrives in seconds</Text></View></View><View style={s.speedCard}><Ionicons name="time-outline" size={19} color="#53616D"/><View><Text style={s.speedName}>Standard</Text><Text style={s.speedSub}>1-3 Working days - Free</Text></View></View></View>
   <Text style={s.noteLabel}>Add a Note (Optional)</Text><View style={s.largeNoteBox}><TextInput style={s.largeNoteInput} value={reference} onChangeText={setReference} placeholder="Add your text" placeholderTextColor="#A0AABA" multiline maxLength={80}/></View>
   <Primary title="Continue" busy={busy||quoting} disabled={!canContinue||!selected||quoting} onPress={async()=>{if(!selected)return;setQuoting(true);const q=await onQuoteTransfer(selected.walletNumber,amountValue);setQuoting(false);if(q){setFeeQuote(q);setPin("");setStage("review")}}}/>
  </>}
 </ScrollView>;
}

function TransferStatus({result,selected,wallet,onHome}:{result:Transfer;selected:Beneficiary;wallet:Wallet|null;onHome:()=>void}){
 const timestamp=new Date().toLocaleString("en-US",{month:"short",day:"2-digit",year:"2-digit",hour:"2-digit",minute:"2-digit",hour12:false});
 return <ScrollView contentContainerStyle={s.transactionPage} showsVerticalScrollIndicator={false}>
  <PageHead title="Transfer Status" onBack={onHome}/>
  <View style={s.statusIcon}><Ionicons name="checkmark" size={35} color="#FFFFFF"/></View><Text style={s.statusTitle}>Transfer Successful</Text><Text style={s.statusAmount}>{money(result.amount,result.currencyCode).replace("$","")}</Text><View style={s.completedPill}><Text style={s.completedText}>Completed</Text></View>
  <View style={s.statusCard}><Line a="Transaction ID" b={"#"+result.transactionNumber}/><Line a="Date & Time" b={timestamp}/><View style={s.statusDivider}/><Line a="Sent to" b={selected.nickname||"e-Pay Customer"}/><Text style={s.statusSub}>{maskWallet(selected.walletNumber)}</Text><Line a="From Account" b="Personal Account"/><Text style={s.statusSub}>{maskWallet(wallet?.walletNumber||"")}</Text></View>
  <Primary title="←  Back to Home" onPress={onHome}/><Pressable style={s.downloadButton} onPress={async()=>{const receiptText=["e-Pay Transfer Receipt","Status: Completed","Amount: "+money(result.amount,result.currencyCode),"Transaction ID: "+result.transactionNumber,"Payment reference: "+result.paymentNumber,"Recipient: "+(selected.nickname||"e-Pay Customer"),"Recipient wallet: "+selected.walletNumber,"Sender wallet: "+(wallet?.walletNumber||"Not available"),"Generated: "+timestamp].join("\n");try{await Share.share({title:"e-Pay Transfer Receipt",message:receiptText});}catch(e){Alert.alert("Receipt unavailable","Could not open the receipt sharing options. Please try again.");}}}><Ionicons name="share-outline" size={16} color="#087F8D"/><Text style={s.downloadText}>Share Receipt</Text></Pressable>
 </ScrollView>;
}


function RecipientProfile({beneficiary}:{beneficiary:Beneficiary}){
 const imageUrl=beneficiary.imageUrl||"https://i.pravatar.cc/160?u="+encodeURIComponent(beneficiary.walletNumber||beneficiary.nickname);
 return <View style={s.recipientProfile}>
  <Image source={{uri:imageUrl}} style={s.recipientProfileImage}/>
  <View style={s.recipientProfileRing}/>
  <Text style={s.recipientProfileName}>{beneficiary.nickname||"e-Pay Customer"}</Text>
  <Text style={s.recipientProfileWallet}>Transferring to {maskWallet(beneficiary.walletNumber)}</Text>
 </View>;
}
function maskWallet(v:string){
 const value=v||"";
 if(value.length<=4)return value;
 return "...."+value.slice(-2);
}

function Transactions({entries,beneficiaries,refreshing,onRefresh,onBack,onSend,onGetQrVouchers,onOpenReceipt}:{entries:Entry[];beneficiaries:Beneficiary[];refreshing:boolean;onRefresh:()=>void;onBack:()=>void;onSend:()=>void;onGetQrVouchers:()=>Promise<QrVoucher[]>;onOpenReceipt:(entry:Entry)=>void}){

 const [qrVouchers,setQrVouchers]=useState<QrVoucher[]>([]);
 const [voucherQrImages,setVoucherQrImages]=useState<Record<string,string>>({});
 const [sharingVoucher,setSharingVoucher]=useState<string|null>(null);
 const captureVoucherQr=(reference:string)=>(node:any)=>{
  if(!node||voucherQrImages[reference])return;
  try{node.toDataURL((raw:string)=>{if(typeof raw==="string"&&raw.trim()){const normalized=raw.startsWith("data:image/")?raw:"data:image/png;base64,"+raw.replace(/^data:[^,]*,/,"");if(/^data:image\/(png|jpeg|jpg);base64,/i.test(normalized))setVoucherQrImages(previous=>previous[reference]?previous:{...previous,[reference]:normalized})}})}catch(e){console.warn("Transaction history voucher QR capture failed",e)}
 };
 const escapeVoucherPdf=(value:unknown)=>String(value??"").replace(/&/g,"&amp;").replace(/</g,"&lt;").replace(/>/g,"&gt;").replace(/"/g,"&quot;").replace(/'/g,"&#39;");
 const shareVoucherPdf=async(v:QrVoucher)=>{
  if(sharingVoucher)return;
  const qr=voucherQrImages[v.voucherReference];
  if(!qr){Alert.alert("Preparing voucher","The QR code is still being prepared. Wait a moment and tap Share voucher again.");return}
  setSharingVoucher(v.voucherReference);
  try{
   const html="<!doctype html><html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'><style>@page{margin:18mm}body{font-family:Arial,sans-serif;color:#172033;padding:12px;text-align:center}.brand{font-size:28px;font-weight:700;color:#0B4CCB}.sub{color:#718096;font-size:12px;margin-top:5px}.card{border:1px solid #E1E8F0;border-radius:18px;padding:22px;margin-top:24px}.qr{display:block;width:240px;height:240px;object-fit:contain;margin:12px auto}.ref{font-size:18px;font-weight:700;overflow-wrap:anywhere}.amount{font-size:27px;font-weight:700;margin:14px}.row{padding:10px;border-bottom:1px solid #E8EDF3;text-align:left}.label{color:#718096;font-size:11px}.value{float:right;font-weight:600;font-size:12px}.notice{font-size:11px;color:#53657B;line-height:1.5;margin-top:20px}.foot{font-size:10px;color:#8B98A8;margin-top:24px}</style></head><body><div class='brand'>e-Pay</div><div class='sub'>Password-protected QR voucher</div><div class='card'><img class='qr' alt='Voucher QR code' src='"+qr.replace(/'/g,"&#39;").replace(/"/g,"&quot;")+"'/><div class='ref'>"+escapeVoucherPdf(v.voucherReference)+"</div><div class='amount'>"+escapeVoucherPdf(money(v.amount,v.currencyCode))+"</div><div class='row'><span class='label'>Status</span><span class='value'>"+escapeVoucherPdf(v.status)+"</span></div><div class='row'><span class='label'>Expires</span><span class='value'>"+escapeVoucherPdf(new Date(v.expiresAt).toLocaleString())+"</span></div><div class='notice'>Keep this voucher secure. Send its password separately through a different channel. This PDF does not contain the password.</div></div><div class='foot'>e-Pay · Keep your credentials private</div></body></html>";
   const file=await Print.printToFileAsync({html,base64:false});
   if(!file?.uri)throw new Error("The PDF file was not created.");
   if(await Sharing.isAvailableAsync())await Sharing.shareAsync(file.uri,{mimeType:"application/pdf",dialogTitle:"Share e-Pay voucher PDF"});else Alert.alert("Voucher PDF ready","PDF saved to "+file.uri);
  }catch(e:any){Alert.alert("PDF export failed",e?.message||"Unable to create voucher PDF.")}
  finally{setSharingVoucher(null)}
 };
 useEffect(()=>{onGetQrVouchers().then(setQrVouchers).catch(()=>{})},[onGetQrVouchers]);
 const [filter,setFilter]=useState<"All"|"Deposits"|"Withdrawals"|"Transfers">("All");
 const [search,setSearch]=useState("");
 const filtered=useMemo(()=>entries.filter(x=>{
  const kind=(x.transactionType+" "+(x.description||"")+" "+(x.direction||"")).toLowerCase();
  const term=search.trim().toLowerCase();
  const searchable=[x.transactionNumber,x.transactionType,x.description,x.reference,x.direction,x.status,String(x.amount),x.currencyCode].filter(Boolean).join(" ").toLowerCase();
  if(term&&!searchable.includes(term))return false;
  if(filter==="Deposits")return /deposit|fund|credit|inbound/.test(kind)||String(x.direction).toUpperCase()==="IN";
  if(filter==="Withdrawals")return /withdraw|cash.?out/.test(kind);
  if(filter==="Transfers")return /transfer|send|receive|payment/.test(kind);
  return true;
 }),[entries,filter,search]);
 const dateLabel=(value:string)=>{const d=new Date(value);return Number.isNaN(d.getTime())?"":d.toLocaleDateString(undefined,{day:"2-digit",month:"2-digit",year:"numeric"});};
 return <ScrollView showsVerticalScrollIndicator={false} contentContainerStyle={s.transactions} refreshControl={<RefreshControl refreshing={refreshing} onRefresh={onRefresh} tintColor="#0B63E8" colors={["#0B63E8"]}/> }>
  <PageHead title="My Transactions" onBack={onBack}/>
  <View style={{flexDirection:"row",alignItems:"center",backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E1E8F0",borderRadius:15,paddingHorizontal:13,minHeight:48,marginTop:12,marginBottom:5}}>
   <Ionicons name="search-outline" size={19} color="#8493A7"/>
   <TextInput value={search} onChangeText={setSearch} placeholder="Search amount, reference or transaction" placeholderTextColor="#98A6B8" style={{flex:1,fontSize:12,color:"#20324D",paddingVertical:10,marginLeft:9}} returnKeyType="search" accessibilityLabel="Search transactions"/>
   {search.length>0&&<Pressable onPress={()=>setSearch("")} accessibilityRole="button" accessibilityLabel="Clear transaction search"><Ionicons name="close-circle" size={18} color="#8493A7"/></Pressable>}
  </View>
  <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={{flexDirection:"row",gap:9,paddingTop:9,paddingBottom:19}}>
   {(["All","Deposits","Withdrawals","Transfers"] as const).map(label=><Pressable key={label} onPress={()=>setFilter(label)} style={{paddingHorizontal:18,paddingVertical:11,borderRadius:24,backgroundColor:filter===label?"#0B4C4B":"#FFFFFF",minHeight:42,justifyContent:"center"}}><Text style={{fontSize:12,fontFamily:"GoogleSansFlex_500Medium",color:filter===label?"#FFFFFF":"#34414D"}}>{label}</Text></Pressable>)}
  </ScrollView>
  {qrVouchers.length>0&&<View style={{marginBottom:18}}><Text style={{fontSize:17,fontFamily:"GoogleSansFlex_700Bold",color:"#172B4D",marginBottom:10}}>QR Vouchers</Text>{qrVouchers.map(v=><View key={v.voucherReference} style={{backgroundColor:"#FFFFFF",borderRadius:22,padding:15,marginBottom:10,borderWidth:1,borderColor:"#E5EBF2"}}><View style={{flexDirection:"row",alignItems:"center",gap:12}}><QRCode value={v.qrPayload} size={96} backgroundColor="#FFFFFF" color="#12233F" getRef={captureVoucherQr(v.voucherReference)}/><View style={{flex:1}}><Text style={{fontSize:14,fontFamily:"GoogleSansFlex_600SemiBold",color:"#253750"}}>{money(v.amount,v.currencyCode)}</Text><Text style={{fontSize:10,color:"#8996A3",marginTop:5}}>{v.voucherReference}</Text><Text style={{fontSize:11,color:v.status==="ACTIVE"?"#29976B":"#8996A3",marginTop:5}}>{v.status} · Expires {new Date(v.expiresAt).toLocaleDateString()}</Text></View></View><Pressable style={[s.scannerCancel,{marginTop:8,opacity:sharingVoucher?0.6:1}]} disabled={!!sharingVoucher} onPress={()=>shareVoucherPdf(v)}><Text style={s.scannerCancelText}>{sharingVoucher===v.voucherReference?"Preparing PDF…":voucherQrImages[v.voucherReference]?"Share / Save Voucher PDF":"Preparing voucher PDF…"}</Text></Pressable></View>)}</View>}
  <View style={s.transactionList}>{filtered.map((x,i)=>{
   const kind=(x.transactionType+" "+(x.description||"")).toLowerCase();
   const incoming=String(x.direction).toUpperCase()==="IN"||/deposit|credit|received|funding/.test(kind);
   const failed=/fail|reject|declin|cancel/.test(kind);
   const label=x.description||x.reference||x.transactionType||"Transaction";
   return <Pressable key={x.transactionNumber+i} style={{minHeight:88,borderRadius:27,backgroundColor:"#FFFFFF",paddingHorizontal:15,paddingVertical:14,flexDirection:"row",alignItems:"center",marginBottom:10}} onPress={()=>onOpenReceipt(x)} accessibilityRole="button" accessibilityLabel={"Open receipt for "+label}>
    <View style={{width:44,height:44,borderRadius:22,backgroundColor:failed?"#FBEDEA":incoming?"#EAF6F0":"#F0F2F5",alignItems:"center",justifyContent:"center",marginRight:12}}><Ionicons name={failed?"close":incoming?"arrow-down":"arrow-up"} size={20} color={failed?"#C45B4C":incoming?"#29976B":"#65717E"}/></View>
    <View style={{flex:1,minWidth:0}}>
     <Text numberOfLines={1} style={{fontSize:13,fontFamily:"GoogleSansFlex_500Medium",color:"#303740"}}>{label}</Text>
     <Text numberOfLines={1} style={{fontSize:10,fontFamily:"GoogleSansFlex_400Regular",color:"#929AA4",marginTop:5}}>{x.transactionType||"Transaction"}{x.reference?" · "+x.reference:""}</Text>
     <Text style={{fontSize:10,fontFamily:"GoogleSansFlex_400Regular",color:"#929AA4",marginTop:3}}>{dateLabel(x.createdAt)}</Text>
    </View>
    <View style={{alignItems:"flex-end",paddingLeft:8}}>
     <Text numberOfLines={1} style={{fontSize:13,fontFamily:"GoogleSansFlex_600SemiBold",color:incoming?"#29976B":"#20252B"}}>{incoming?"+":"−"} {money(x.amount,x.currencyCode)}</Text>
     <Text style={{fontSize:10,fontFamily:"GoogleSansFlex_400Regular",color:"#929AA4",marginTop:5}}>{failed?"Unsuccessful":"View details"}</Text>
    </View>
   </Pressable>
  })}{!filtered.length&&<View style={{padding:28,alignItems:"center",backgroundColor:"#FFFFFF",borderRadius:24}}><Ionicons name="receipt-outline" size={27} color="#8996A3"/><Text style={{fontSize:13,fontFamily:"GoogleSansFlex_600SemiBold",color:"#34414D",marginTop:10}}>{entries.length?"No matching transactions":"No transactions yet"}</Text><Text style={{fontSize:11,fontFamily:"GoogleSansFlex_400Regular",color:"#8996A3",marginTop:5,textAlign:"center"}}>{entries.length?"Try another category.":"Your activity will appear here."}</Text></View>}</View>
 </ScrollView>;
}

function Profile({customer,wallet,entries,onGetFullStatement,onBack,onLogout,onSetPin}:{customer:{firstName:string;lastName:string;customerNumber:string}|null;wallet:Wallet|null;entries:Entry[];onGetFullStatement:()=>Promise<{entries:Entry[];availableBalance?:number;ledgerBalance?:number;currencyCode?:string}>;onBack:()=>void;onLogout:()=>void;onSetPin:()=>void;}){
 const [profileImage,setProfileImage]=useState("");
 const [detailsOpen,setDetailsOpen]=useState(false);
 const [supportOpen,setSupportOpen]=useState(false);
 useEffect(()=>{AsyncStorage.getItem("epay.profile.image").then(v=>{if(v)setProfileImage(v)}).catch(()=>{})},[]);
 const displayName=customer?.firstName ? customer.firstName+" "+(customer.lastName||"") : "e-Pay Customer";
 const [statementBusy,setStatementBusy]=useState(false);
 const escapeHtml=(value:unknown)=>String(value??"").replace(/&/g,"&amp;").replace(/</g,"&lt;").replace(/>/g,"&gt;").replace(/"/g,"&quot;").replace(/'/g,"&#39;");
 const exportStatement=async()=>{
  if(statementBusy)return;
  setStatementBusy(true);
  try{
   const statement=await onGetFullStatement();
   const statementEntries=statement.entries||[];
   const currency=statement.currencyCode||wallet?.currencyCode||"USD";
   const statementBalance=statement.availableBalance??wallet?.availableBalance??0;
   const rows=statementEntries.map(entry=>`<tr><td>${escapeHtml(entry.createdAt?new Date(entry.createdAt).toLocaleString():"—")}</td><td>${escapeHtml(entry.transactionNumber||"—")}</td><td>${escapeHtml(entry.description||entry.transactionType||"Transaction")}</td><td>${escapeHtml(entry.direction||"—")}</td><td class="amount">${escapeHtml(money(entry.amount,currency))}</td><td>${escapeHtml(entry.status||"RECORDED")}</td></tr>`).join("");
   const html=`<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1"><style>body{font-family:Arial,sans-serif;color:#172B4D;padding:24px}h1{font-size:24px;margin-bottom:4px}.muted{color:#64748b;font-size:11px}.summary{background:#eef5ff;padding:14px;border-radius:10px;margin:18px 0}table{width:100%;border-collapse:collapse;font-size:10px}th,td{padding:8px 5px;border-bottom:1px solid #dbe4f0;text-align:left;vertical-align:top}th{background:#f3f6fb}.amount{white-space:nowrap;text-align:right}.footer{margin-top:24px;font-size:10px;color:#64748b}</style></head><body><h1>e-Pay Account Statement</h1><div class="muted">Generated ${escapeHtml(new Date().toLocaleString())}</div><div class="summary"><b>Account holder:</b> ${escapeHtml(displayName)}<br><b>Customer number:</b> ${escapeHtml(customer?.customerNumber||"—")}<br><b>Wallet number:</b> ${escapeHtml(wallet?.walletNumber||"—")}<br><b>Currency:</b> ${escapeHtml(currency)}<br><b>Available balance at export:</b> ${escapeHtml(money(statementBalance,currency))}<br><b>Transactions included:</b> ${statementEntries.length}</div><table><thead><tr><th>Date</th><th>Transaction ID</th><th>Description</th><th>Direction</th><th>Amount</th><th>Status</th></tr></thead><tbody>${rows||'<tr><td colspan="6">No transactions are available for this statement.</td></tr>'}</tbody></table><div class="footer">This statement is generated from transaction records returned by e-Pay. Contact support if you believe any entry is incorrect.</div></body></html>`;
   const file=await Print.printToFileAsync({html});
   const canShare=await Sharing.isAvailableAsync();
   if(canShare)await Sharing.shareAsync(file.uri,{mimeType:"application/pdf",dialogTitle:"e-Pay account statement"});
   else Alert.alert("Statement ready","The PDF statement was saved to "+file.uri);
  }catch(e:any){Alert.alert("Statement export failed",e?.message||"Unable to create your statement. Please try again.")}
  finally{setStatementBusy(false)}
 };
 const fallback="https://i.pravatar.cc/160?u="+encodeURIComponent(customer?.customerNumber||wallet?.walletNumber||"epay");
 const pickPhoto=async()=>{
  const permission=await ImagePicker.requestMediaLibraryPermissionsAsync();
  if(!permission.granted){Alert.alert("Photo access needed","Allow e-Pay to access your photos so you can choose a profile picture.");return}
  const result=await ImagePicker.launchImageLibraryAsync({mediaTypes:["images"],allowsEditing:true,aspect:[1,1],quality:0.85});
  if(!result.canceled&&result.assets?.[0]?.uri){const uri=result.assets[0].uri;setProfileImage(uri);await AsyncStorage.setItem("epay.profile.image",uri)}
 };
 return <View style={s.profileRoot}>
  <ScrollView contentContainerStyle={s.profilePage} showsVerticalScrollIndicator={false}>
   <PageHead title="Profile" onBack={onBack}/>
   <View style={s.profileCard}>
    <Pressable style={s.profilePhotoWrap} onPress={pickPhoto}>
     <Image source={{uri:profileImage||fallback}} style={s.profileAvatar}/>
     <View style={s.profileCamera}><Ionicons name="camera-outline" size={14} color="#FFFFFF"/></View>
    </Pressable>
    <View style={s.profileIdentity}><Text style={s.profileName}>{displayName}</Text><Text style={s.profileSub}>{customer?.customerNumber||wallet?.walletNumber||"Wallet"}</Text><Pressable onPress={pickPhoto}><Text style={s.changePhoto}>Change photo</Text></Pressable></View>
   </View>
   <Text style={s.profileSection}>ACCOUNT & SECURITY</Text>
   <View style={s.profileMenu}>
    <Pressable style={s.profileAccordionButton} onPress={()=>setDetailsOpen(v=>!v)}>
     <Ionicons name="person-outline" size={19} color="#52616D"/>
     <Text style={s.menuText}>Personal details</Text>
     <Ionicons name={detailsOpen?"chevron-up":"chevron-down"} size={17} color="#8D99A3"/>
    </Pressable>
    {detailsOpen&&<View style={s.profileDetailsPanel}>
     <View style={s.profileDetailRow}><Text style={s.profileDetailLabel}>Full name</Text><Text style={s.profileDetailValue}>{displayName}</Text></View>
     <View style={s.profileDetailRow}><Text style={s.profileDetailLabel}>Customer number</Text><Text style={s.profileDetailValue}>{customer?.customerNumber||"—"}</Text></View>
     <View style={s.profileDetailRow}><Text style={s.profileDetailLabel}>Wallet</Text><Text style={s.profileDetailValue}>{wallet?.walletNumber||"—"}</Text></View>
     <View style={s.profileDetailRowLast}><Text style={s.profileDetailLabel}>Currency</Text><Text style={s.profileDetailValue}>{wallet?.currencyCode||"USD"}</Text></View>
    </View>}
    <Pressable style={s.profileMenuButton} onPress={onSetPin}><Menu title="Transaction PIN" icon="shield-checkmark-outline"/></Pressable>
    <Pressable style={s.profileMenuButton} onPress={exportStatement} disabled={statementBusy}><Menu title={statementBusy?"Preparing statement…":"Download account statement (PDF)"} icon="document-text-outline"/></Pressable>
    <Pressable style={s.profileMenuButton} onPress={()=>setSupportOpen(true)}><Menu title="Help & support" icon="chatbubble-ellipses-outline"/></Pressable>
   </View>
   <Pressable style={s.logout} onPress={onLogout}><Text style={s.logoutText}>Log out</Text></Pressable>
  </ScrollView>
  {supportOpen&&<SupportChat onClose={()=>setSupportOpen(false)}/>}
 </View>;
}

function SupportChat({onClose}:{onClose:()=>void}){
 const [message,setMessage]=useState("");
 const [messages,setMessages]=useState<{id:number;from:"bot"|"user";text:string}[]>([
  {id:1,from:"bot",text:"Hi! I’m e-Pay Support. How can I help you today?"},
  {id:2,from:"bot",text:"You can ask me about your account, payments, transfers, PIN or transactions."}
 ]);
 const send=()=>{
  const value=message.trim();
  if(!value)return;
  const lower=value.toLowerCase();
  let reply="Thanks. I can help with account, payment and transaction questions. Tell me a little more about what you need.";
  if(lower.includes("pin")) reply="For your transaction PIN, open Profile → Transaction PIN. Never share your PIN with anyone.";
  else if(lower.includes("transfer")||lower.includes("send")) reply="For a transfer, choose Send Money, select a saved recipient, enter the amount and confirm with your transaction PIN.";
  else if(lower.includes("payment")||lower.includes("bill")) reply="For payment support, tell me which payment or bill you are having trouble with and I’ll guide you.";
  else if(lower.includes("transaction")||lower.includes("history")) reply="Open Transactions from the bottom menu to review your transaction history and activity.";
  else if(lower.includes("account")||lower.includes("wallet")) reply="Your wallet balance and account details are available on the Home screen.";
  setMessages(prev=>[...prev,{id:Date.now(),from:"user",text:value},{id:Date.now()+1,from:"bot",text:reply}]);
  setMessage("");
 };
 return <KeyboardAvoidingView style={s.supportOverlay} behavior={Platform.OS==="ios"?"padding":undefined}>
  <View style={s.supportSheet}>
   <View style={s.supportHeader}>
    <View style={s.supportTitleRow}><View style={s.supportBotIcon}><Ionicons name="chatbubbles-outline" size={19} color="#0B63E8"/></View><View><Text style={s.supportTitle}>e-Pay Support</Text><Text style={s.supportOnline}>● Online assistant</Text></View></View>
    <Pressable style={s.supportClose} onPress={onClose}><Ionicons name="close" size={21} color="#52616D"/></Pressable>
   </View>
   <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={s.supportQuickRow}>
    {["How do I send money?","My PIN","Transaction history"].map(q=><Pressable key={q} style={s.supportChip} onPress={()=>setMessage(q)}><Text style={s.supportChipText}>{q}</Text></Pressable>)}
   </ScrollView>
   <ScrollView style={s.supportMessages} contentContainerStyle={s.supportMessagesContent} showsVerticalScrollIndicator={false}>
    {messages.map(m=><View key={m.id} style={[s.supportBubble,m.from==="user"?s.supportUserBubble:s.supportBotBubble]}><Text style={[s.supportBubbleText,m.from==="user"&&s.supportUserText]}>{m.text}</Text></View>)}
   </ScrollView>
   <View style={s.supportComposer}>
    <TextInput style={s.supportInput} value={message} onChangeText={setMessage} placeholder="Type your message..." placeholderTextColor="#98A4AF" multiline maxLength={250}/>
    <Pressable style={[s.supportSend,message.trim()&&s.supportSendActive]} onPress={send} disabled={!message.trim()}><Ionicons name="arrow-up" size={19} color="#FFFFFF"/></Pressable>
   </View>
   <Text style={s.supportDisclaimer}>For urgent account or transaction issues, contact official e-Pay support.</Text>
  </View>
 </KeyboardAvoidingView>;
}

function Receipt({receipt,onHome,onDetails}:{receipt:Transfer;onHome:()=>void;onDetails:()=>void}){
 return <ScrollView contentContainerStyle={s.receiptPage}><View style={s.successCircle}><Ionicons name="checkmark" size={38} color="#fff"/></View><Text style={s.receiptTitle}>Payment sent</Text><Text style={s.receiptAmount}>{money(receipt.amount,receipt.currencyCode)}</Text><Text style={s.receiptStatus}>{receipt.status}</Text><View style={s.receiptCard}><Line a="Payment number" b={receipt.paymentNumber}/><Line a="Transaction" b={receipt.transactionNumber}/><Line a="Currency" b={receipt.currencyCode}/><Line a="Amount" b={money(receipt.amount,receipt.currencyCode)} strong/></View><Primary title="View payment details" onPress={onDetails}/><Pressable style={s.secondaryButton} onPress={onHome}><Text style={s.secondaryText}>Back to wallet</Text></Pressable></ScrollView>;
}

function PaymentDetailView({detail,onBack}:{detail:PaymentDetail;onBack:()=>void}){
 return <ScrollView contentContainerStyle={s.receiptPage}><PageHead title="Payment details" onBack={onBack}/><View style={s.detailStatus}><Ionicons name="checkmark-circle" size={22} color="#3E765D"/><Text style={s.detailStatusText}>{detail.status}</Text></View><View style={s.receiptCard}><Line a="Payment number" b={detail.paymentNumber}/><Line a="Transaction" b={detail.transactionNumber}/><Line a="Amount" b={money(detail.amount,detail.currencyCode)} strong/><Line a="Fee" b={money(detail.feeAmount,detail.currencyCode)}/><Line a="Tax" b={money(detail.taxAmount,detail.currencyCode)}/><Line a="Total" b={money(detail.totalAmount,detail.currencyCode)} strong/><Line a="Method" b={detail.paymentMethod}/><Line a="Reference" b={detail.reference||"—"}/><Line a="Created" b={formatDate(detail.createdAt)}/><Line a="Completed" b={formatDate(detail.completedAt)}/></View></ScrollView>;
}

function TransactionReceipt({entry,onBack}:{entry:Entry;onBack:()=>void}) {
 const credit=entry.direction==="CREDIT";
 const title=entry.reference||entry.transactionType.replaceAll("_"," ");
 const date=formatDate(entry.createdAt);
 const html=`<!doctype html><html><head><meta name="viewport" content="width=device-width, initial-scale=1"><style>
 body{font-family:Arial,sans-serif;color:#172033;padding:28px} .brand{color:#0B4CCB;font-size:25px;font-weight:700} .sub{color:#66758A;font-size:12px} .status{margin:24px 0;padding:12px;border-radius:10px;background:#EAF5EF;color:#2D7B59;font-weight:bold} .amount{font-size:30px;font-weight:bold;margin:12px 0 24px} .row{padding:14px 0;border-bottom:1px solid #E5EAF0;display:flex;justify-content:space-between;gap:24px} .label{color:#6E7E91} .value{text-align:right;font-weight:600;overflow-wrap:anywhere} .foot{margin-top:30px;color:#8A96A6;font-size:11px;text-align:center}
 </style></head><body><div class="brand">e-Pay</div><div class="sub">Transaction receipt</div><div class="status">${(entry.direction==="CREDIT"?"Money received":"Payment recorded")} · ${entry.transactionType.replaceAll("_"," ")}</div><div class="amount">${credit?"+":"−"}${money(entry.amount,entry.currencyCode)}</div>
 <div class="row"><span class="label">Transaction ID</span><span class="value">${entry.transactionNumber}</span></div><div class="row"><span class="label">Description</span><span class="value">${title}</span></div><div class="row"><span class="label">Direction</span><span class="value">${entry.direction}</span></div><div class="row"><span class="label">Currency</span><span class="value">${entry.currencyCode}</span></div><div class="row"><span class="label">Amount</span><span class="value">${money(entry.amount,entry.currencyCode)}</span></div><div class="row"><span class="label">Date & time</span><span class="value">${date}</span></div><div class="foot">Generated by e-Pay · Keep this receipt for your records.</div></body></html>`;
 const [busy,setBusy]=useState(false);
 const download=async()=>{
  if(busy)return;
  setBusy(true);
  try{
   if(Platform.OS==="android"){
    // Android's native print sheet includes "Save as PDF". Use it directly
    // instead of first creating a cache file, which is failing in this device.
    await Print.printAsync({html});
    return;
   }
   // iOS supports exporting a PDF file and opening the native share sheet.
   const file=await Print.printToFileAsync({html,base64:false});
   const canShare=await Sharing.isAvailableAsync();
   if(canShare){
    await Sharing.shareAsync(file.uri,{mimeType:"application/pdf",dialogTitle:"Save or share e-Pay receipt",UTI:"com.adobe.pdf"});
   }else{
    await Print.printAsync({html});
   }
  }catch(error){
   const reason=error instanceof Error?error.message:"Unknown print error";
   console.error("e-Pay receipt export failed",error);
   Alert.alert("Receipt unavailable","Could not open the receipt export screen. "+reason.slice(0,180));
  }finally{
   setBusy(false);
  }
 };
 return <ScrollView contentContainerStyle={s.receiptPage} showsVerticalScrollIndicator={false}><PageHead title="Transaction Receipt" onBack={onBack}/><View style={s.successCircle}><Ionicons name="receipt-outline" size={34} color="#FFFFFF"/></View><Text style={s.receiptTitle}>{credit?"Money Received":"Transaction Receipt"}</Text><Text style={s.receiptAmount}>{money(entry.amount,entry.currencyCode)}</Text><Text style={s.receiptStatus}>{entry.direction==="CREDIT"?"CREDIT":"DEBIT"} · RECORDED</Text><View style={s.receiptCard}><Line a="Transaction ID" b={entry.transactionNumber}/><Line a="Description" b={title}/><Line a="Direction" b={entry.direction}/><Line a="Currency" b={entry.currencyCode}/><Line a="Amount" b={money(entry.amount,entry.currencyCode)} strong/><Line a="Date & Time" b={date}/></View><Primary title={busy?"Preparing PDF…":"Download / Share PDF Receipt"} busy={busy} disabled={busy} onPress={download}/><Pressable style={s.secondaryButton} onPress={onBack}><Text style={s.secondaryText}>Back to Transactions</Text></Pressable></ScrollView>;
}

function Tx({item}:{item:Entry}){const credit=item.direction==="CREDIT";return <View style={s.tx}><Avatar initials={credit?"IN":"OU"} credit={credit}/><View style={s.txMain}><Text style={s.txName}>{item.reference||item.transactionType.replaceAll("_"," ")}</Text><Text style={s.txDate}>{formatDate(item.createdAt)}</Text></View><Text style={[s.txAmount,credit&&s.credit]}>{credit?"+":"−"}{money(item.amount,item.currencyCode)}</Text></View>}
function Action({icon,title,onPress}:{icon:any;title:string;onPress:()=>void}){return <Pressable style={s.action} onPress={onPress}><View style={s.actionIcon}><Ionicons name={icon} size={20} color="#0B63E8"/></View><Text style={s.actionText}>{title}</Text></Pressable>}
function Quick({icon,title,onPress}:{icon:any;title:string;onPress:()=>void}){return <Pressable style={s.quick} onPress={onPress}><View style={s.quickIcon}><Ionicons name={icon} size={21} color="#FFFFFF"/></View><Text style={s.quickText}>{title}</Text></Pressable>}
function PageHead({title,onBack}:{title:string;onBack:()=>void}){return <View style={s.pageHead}><Pressable style={s.back} onPress={onBack}><Ionicons name="chevron-back" size={20} color="#1F2C37"/></Pressable><Text style={s.pageTitle}>{title}</Text><View style={{width:40}}/></View>}
function Line({a,b,strong}:{a:string;b:string;strong?:boolean}){return <View style={s.line}><Text style={s.lineA}>{a}</Text><Text style={[s.lineB,strong&&s.strong]} numberOfLines={2}>{b}</Text></View>}
function Avatar({initials,credit,light}:{initials:string;credit?:boolean;light?:boolean}){return <View style={[s.avatar,credit&&s.avatarCredit,light&&s.avatarLight]}><Text style={[s.avatarText,light&&s.avatarTextLight]}>{initials}</Text></View>}
function initials(v:string){return v.trim().split(/\s+/).filter(Boolean).slice(0,2).map(x=>x[0]).join("").toUpperCase()||"EP"}
function formatDate(v:string){return v?new Date(v).toLocaleString("en-US",{month:"short",day:"numeric",year:"numeric",hour:"numeric",minute:"2-digit"}):"—"}

function Field({label,value,onChangeText,placeholder,keyboardType,secure,maxLength,autoCapitalize}:{label:string;value:string;onChangeText:(v:string)=>void;placeholder?:string;keyboardType?:any;secure?:boolean;maxLength?:number;autoCapitalize?:any}){
 return <View style={s.field}><Text style={s.fieldLabel}>{label}</Text><TextInput style={s.input} value={value} onChangeText={onChangeText} placeholder={placeholder} placeholderTextColor="#9AA4AD" keyboardType={keyboardType} secureTextEntry={secure} maxLength={maxLength} autoCapitalize={autoCapitalize||"none"}/></View>
}
function Primary({title,onPress,busy,disabled}:{title:string;onPress:()=>void;busy?:boolean;disabled?:boolean}){return <Pressable style={[s.primary,disabled&&s.primaryDisabled]} onPress={onPress} disabled={disabled||busy}>{busy?<ActivityIndicator color="#fff"/>:<Text style={s.primaryText}>{title}</Text>}</Pressable>}
function Sheet({title,onClose,children}:{title:string;onClose:()=>void;children:React.ReactNode}){return <KeyboardAvoidingView style={s.overlay} behavior={Platform.OS==="ios"?"padding":undefined}><View style={s.sheet}><View style={s.sheetHead}><Text style={s.sheetTitle}>{title}</Text><Pressable onPress={onClose}><Ionicons name="close" size={24} color="#66737D"/></Pressable></View>{children}</View></KeyboardAvoidingView>}
function Menu({title,icon}:{title:string;icon:any}){return <View style={s.menu}><Ionicons name={icon} size={19} color="#52616D"/><Text style={s.menuText}>{title}</Text><Ionicons name="chevron-forward" size={16} color="#A1AAB1"/></View>}
function Bottom({tab,go}:{tab:string;go:(x:string)=>void}){return <View style={s.bottom}><Nav icon="home" text="Home" active={tab==="home"} onPress={()=>go("home")}/><Nav icon="wallet-outline" text="Transactions" active={tab==="wallet"} onPress={()=>go("wallet")}/><Pressable style={s.fab} onPress={()=>go("qr")}><Ionicons name="scan-outline" size={25} color="#fff"/></Pressable><Nav icon="card-outline" text="Cards" onPress={()=>go("cards")}/><Nav icon="person-outline" text="Profile" active={tab==="profile"} onPress={()=>go("profile")}/></View>}
function Nav({icon,text,active,onPress}:{icon:any;text:string;active?:boolean;onPress:()=>void}){return <Pressable style={s.nav} onPress={onPress}><Ionicons name={icon} size={19} color={active?"#3F5D90":"#8B969F"}/><Text style={[s.navText,active&&s.navActive]}>{text}</Text></Pressable>}

const s=StyleSheet.create({
 root:{flex:1,backgroundColor:"#F5F8FC"},flex:{flex:1},home:{paddingBottom:115,paddingTop:8},homeHeader:{marginHorizontal:20,marginBottom:15,flexDirection:"row",justifyContent:"space-between",alignItems:"center"},welcomeRow:{flexDirection:"row",alignItems:"center",gap:11},welcomeText:{justifyContent:"center"},welcomeSmall:{fontSize:11,fontFamily:"GoogleSansFlex_400Regular",color:"#7D8EA8"},welcomeName:{fontSize:18,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#172B4D",marginTop:2},notificationButton:{width:44,height:44,borderRadius:22,backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E1E8F2",alignItems:"center",justifyContent:"center",shadowColor:"#17346E",shadowOpacity:.08,shadowRadius:10,shadowOffset:{width:0,height:4},elevation:3},notificationDot:{position:"absolute",right:10,top:9,width:7,height:7,borderRadius:4,backgroundColor:"#E53935",borderWidth:1,borderColor:"#FFFFFF"},balanceCard:{marginHorizontal:20,borderRadius:23,backgroundColor:"#0B63E8",padding:19,shadowColor:"#0B63E8",shadowOpacity:.22,shadowRadius:16,shadowOffset:{width:0,height:8},elevation:6},balanceHeader:{flexDirection:"row",justifyContent:"space-between",alignItems:"center"},balanceCardLabel:{fontSize:12,fontFamily:"GoogleSansFlex_500Medium",color:"#DCE9FF"},balanceAmount:{fontSize:36,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",color:"#FFFFFF",marginTop:8,letterSpacing:-.8},walletLoading:{height:38,borderRadius:19,backgroundColor:"#FFFFFF22",flexDirection:"row",alignItems:"center",paddingHorizontal:13,marginTop:14,gap:8},walletLoadingText:{flex:1,fontSize:10,fontFamily:"GoogleSansFlex_500Medium",color:"#FFFFFF"},quickCard:{marginHorizontal:20,marginTop:13,borderRadius:22,backgroundColor:"#123F82",paddingHorizontal:14,paddingVertical:16,flexDirection:"row",justifyContent:"space-between"},legacyQuick:{width:"22%",alignItems:"center"},legacyQuickIcon:{width:49,height:49,borderRadius:16,backgroundColor:"#2E70E8",alignItems:"center",justifyContent:"center",shadowColor:"#061B3B",shadowOpacity:.14,shadowRadius:7,shadowOffset:{width:0,height:3},elevation:3},legacyQuickText:{fontSize:10,fontFamily:"GoogleSansFlex_600SemiBold",fontWeight:"600",color:"#FFFFFF",marginTop:7},hero:{backgroundColor:"#123F82",paddingHorizontal:20,paddingTop:16,paddingBottom:22,borderBottomLeftRadius:28,borderBottomRightRadius:28},heroTop:{flexDirection:"row",justifyContent:"space-between",alignItems:"center"},heroActions:{flexDirection:"row",alignItems:"center",gap:9},heroBell:{width:38,height:38,borderRadius:19,backgroundColor:"#FFFFFF22",alignItems:"center",justifyContent:"center"},hello:{fontSize:22,fontFamily:"GoogleSansFlex_500Medium",fontWeight:"500",color:"#FFFFFF",marginTop:13},accountPill:{alignSelf:"flex-start",flexDirection:"row",alignItems:"center",gap:5,backgroundColor:"#FFFFFF18",borderWidth:1,borderColor:"#FFFFFF25",borderRadius:15,paddingHorizontal:10,paddingVertical:5,marginTop:7},accountText:{fontSize:9,fontFamily:"GoogleSansFlex_500Medium",fontWeight:"500",color:"#DCE9FF"},balance:{backgroundColor:"#FFFFFF",borderRadius:20,padding:17,marginTop:17,shadowColor:"#081D3B",shadowOpacity:.13,shadowRadius:12,shadowOffset:{width:0,height:5},elevation:4},balanceTop:{flexDirection:"row",justifyContent:"space-between",alignItems:"center"},legacyBalanceLabel:{flexDirection:"row",alignItems:"center",gap:7},balanceLabelText:{fontSize:11,fontFamily:"GoogleSansFlex_500Medium",fontWeight:"500",color:"#53616D"},amount:{fontSize:31,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#142A4D",marginTop:9,letterSpacing:-.5},walletRef:{fontFamily:"GoogleSansFlex_400Regular",fontSize:9,color:"#8A98A9",marginTop:4},quickRow:{flexDirection:"row",justifyContent:"space-between",marginTop:19},quick:{width:"23%",alignItems:"center"},quickIcon:{width:49,height:49,borderRadius:17,backgroundColor:"#0B63E8",alignItems:"center",justifyContent:"center",shadowColor:"#0B63E8",shadowOpacity:.2,shadowRadius:8,shadowOffset:{width:0,height:3},elevation:3},quickText:{fontSize:9,fontFamily:"GoogleSansFlex_600SemiBold",fontWeight:"600",color:"#FFFFFF",marginTop:7},testBanner:{marginTop:12,backgroundColor:"#EEF5FF",borderWidth:1,borderColor:"#D8E7FF",borderRadius:17,padding:13,flexDirection:"row",alignItems:"center",gap:10},testBannerIcon:{width:38,height:38,borderRadius:12,backgroundColor:"#FFFFFF",alignItems:"center",justifyContent:"center"},testBannerMain:{flex:1},testBannerTitle:{fontSize:11,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",color:"#17346E"},testBannerText:{fontSize:9,fontFamily:"GoogleSansFlex_400Regular",color:"#63758D",lineHeight:14,marginTop:3},promo:{marginHorizontal:20,marginTop:15,borderRadius:18,backgroundColor:"#EAF2FF",padding:14,flexDirection:"row",alignItems:"center"},promoIcon:{width:38,height:38,borderRadius:19,backgroundColor:"#0B63E8",alignItems:"center",justifyContent:"center"},promoMain:{flex:1,marginLeft:11},promoTitle:{fontSize:12,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#142A4D"},promoText:{fontSize:9,fontFamily:"GoogleSansFlex_400Regular",color:"#6E82A0",marginTop:3,lineHeight:14},section:{fontSize:18,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#172B4D",marginTop:22,marginBottom:10},actionGrid:{marginHorizontal:20,flexDirection:"row",flexWrap:"wrap",justifyContent:"space-between",rowGap:13},action:{width:"23.2%",alignItems:"center"},actionIcon:{width:58,height:58,borderRadius:18,backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E0E8F2",alignItems:"center",justifyContent:"center",shadowColor:"#17346E",shadowOpacity:.06,shadowRadius:8,shadowOffset:{width:0,height:3},elevation:2},actionText:{fontSize:9,fontFamily:"GoogleSansFlex_500Medium",fontWeight:"500",color:"#43566F",marginTop:7,textAlign:"center"},sectionHead:{flexDirection:"row",justifyContent:"space-between",alignItems:"center",marginHorizontal:20,marginTop:24,marginBottom:10},see:{fontSize:10,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#0B4CCB"},txCard:{marginHorizontal:20,backgroundColor:"#FFFFFF",borderRadius:19,borderWidth:1,borderColor:"#E0E7ED",paddingHorizontal:14},legacyTx:{flexDirection:"row",alignItems:"center",paddingVertical:13,borderBottomWidth:1,borderBottomColor:"#E9EDF1",gap:10},legacyTxMain:{flex:1},legacyTxName:{fontSize:11,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#34414D"},legacyTxDate:{fontSize:9,fontFamily:"GoogleSansFlex_400Regular",color:"#8A959E",marginTop:3},legacyTxAmount:{fontSize:11,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#37444F"},credit:{color:"#2E8152"},empty:{paddingVertical:30,alignItems:"center"},emptyText:{fontSize:12,fontFamily:"GoogleSansFlex_500Medium",color:"#65758B"},emptyHint:{fontSize:10,fontFamily:"GoogleSansFlex_400Regular",color:"#9AA8B8",marginTop:5},sandbox:{textAlign:"center",fontSize:8,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",letterSpacing:1.1,color:"#9AA4AB",marginTop:18},fundShortcut:{alignSelf:"center",flexDirection:"row",alignItems:"center",gap:6,paddingVertical:12},fundShortcutText:{fontSize:10,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#0B4CCB"},avatar:{width:40,height:40,borderRadius:14,backgroundColor:"#DCE5EF",alignItems:"center",justifyContent:"center"},avatarCredit:{backgroundColor:"#DCEBE4"},avatarLight:{backgroundColor:"#FFFFFF20",borderWidth:1,borderColor:"#FFFFFF40"},avatarText:{fontSize:10,fontFamily:"GoogleSansFlex_900Black",fontWeight:"900",color:"#4A6077"},avatarTextLight:{color:"#FFFFFF"},sendPage:{padding:20,paddingBottom:150},sendLogo:{alignSelf:"center",marginTop:6,marginBottom:6},sectionHeadSend:{flexDirection:"row",justifyContent:"space-between",alignItems:"center",marginTop:3},recipientInputCard:{height:58,borderWidth:1,borderColor:"#DCE3E8",borderRadius:13,backgroundColor:"#FFFFFF",paddingHorizontal:13,flexDirection:"row",alignItems:"center",gap:10},recipientInputMain:{flex:1},recipientInputLabel:{fontSize:11,fontFamily:"GoogleSansFlex_600SemiBold",fontWeight:"600",color:"#52616D"},recipientInputValue:{fontSize:9,fontFamily:"GoogleSansFlex_400Regular",color:"#89949D",marginTop:3},scanBox:{width:36,height:36,borderRadius:10,backgroundColor:"#EEF4FF",alignItems:"center",justifyContent:"center"},amountRow:{height:60,borderWidth:1,borderColor:"#DCE3E8",borderRadius:13,backgroundColor:"#FFFFFF",flexDirection:"row",alignItems:"center",overflow:"hidden"},currencyBox:{height:"100%",paddingHorizontal:13,flexDirection:"row",alignItems:"center",gap:7,borderRightWidth:1,borderRightColor:"#E2E8EF"},currencyFlag:{width:24,height:24,borderRadius:12,backgroundColor:"#E8F0FF",textAlign:"center",textAlignVertical:"center",fontSize:12,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#0B4CCB"},currencyText:{fontSize:12,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#24364C"},amountInput:{flex:1,height:58,paddingHorizontal:14,fontSize:22,fontFamily:"GoogleSansFlex_500Medium",fontWeight:"500",color:"#1C2D45"},noteBox:{height:58,borderWidth:1,borderColor:"#DCE3E8",borderRadius:13,backgroundColor:"#FFFFFF",paddingHorizontal:13,flexDirection:"row",alignItems:"center",gap:10},noteInput:{flex:1,height:56,paddingHorizontal:0,fontSize:12,fontFamily:"GoogleSansFlex_400Regular",color:"#182633"},pageHead:{height:48,flexDirection:"row",alignItems:"center",justifyContent:"space-between",marginBottom:8},back:{width:40,height:40,borderRadius:12,backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E0E7ED",alignItems:"center",justifyContent:"center"},pageTitle:{fontSize:20,fontFamily:"GoogleSansFlex_700Bold",color:"#24313C"},recipientCard:{backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E0E7ED",borderRadius:18,paddingHorizontal:14},beneficiary:{minHeight:66,borderBottomWidth:1,borderBottomColor:"#EDF0F3",flexDirection:"row",alignItems:"center",gap:10},beneficiaryActive:{backgroundColor:"#F0F4F9"},benMain:{flex:1},benName:{fontSize:11,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#35424D"},benWallet:{fontFamily:"GoogleSansFlex_400Regular",fontSize:9,color:"#89949D",marginTop:4},benRemove:{width:30,height:30,alignItems:"center",justifyContent:"center"},addBeneficiary:{height:55,flexDirection:"row",alignItems:"center",gap:8},addText:{fontSize:11,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#0B4CCB"},emptySmall:{fontFamily:"GoogleSansFlex_400Regular",fontSize:10,color:"#8A959D",paddingVertical:15},formCard:{backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E0E7ED",borderRadius:18,padding:15},available:{fontFamily:"GoogleSansFlex_400Regular",fontSize:9,color:"#7E8992",marginTop:3},field:{marginBottom:13},fieldLabel:{fontSize:10,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#596772",marginBottom:6},input:{height:48,borderWidth:1,borderColor:"#DCE3E8",borderRadius:12,backgroundColor:"#FFFFFF",paddingHorizontal:13,fontSize:13,color:"#182633"},pinInput:{height:58,borderWidth:1,borderColor:"#DCE3E8",borderRadius:14,backgroundColor:"#FFFFFF",textAlign:"center",fontSize:22,letterSpacing:7,color:"#182633",marginBottom:14},primary:{height:54,borderRadius:27,backgroundColor:"#0B4CCB",alignItems:"center",justifyContent:"center",marginTop:18,marginBottom:8},primaryDisabled:{opacity:.45},primaryText:{fontSize:12,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#fff"},confirmCard:{backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E0E7ED",borderRadius:20,padding:20},muted:{fontFamily:"GoogleSansFlex_400Regular",fontSize:10,color:"#89949D"},confirmAmount:{fontSize:31,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",color:"#1E2C37",marginTop:7},confirmTo:{fontSize:13,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#35424D",marginTop:15},confirmWallet:{fontFamily:"GoogleSansFlex_400Regular",fontSize:10,color:"#89949D",marginTop:4},divider:{height:1,backgroundColor:"#E7ECF0",marginVertical:15},line:{minHeight:35,flexDirection:"row",alignItems:"center",justifyContent:"space-between",gap:15},lineA:{fontFamily:"GoogleSansFlex_400Regular",fontSize:10,color:"#7D8992"},lineB:{fontSize:10,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#34414C",maxWidth:"62%",textAlign:"right"},strong:{fontSize:12,fontFamily:"GoogleSansFlex_900Black",fontWeight:"900",color:"#26333E"},transactions:{paddingHorizontal:20,paddingTop:10,paddingBottom:125},transactionsSectionHead:{flexDirection:"row",justifyContent:"space-between",alignItems:"center",marginTop:14,marginBottom:10},activityHead:{flexDirection:"row",justifyContent:"space-between",alignItems:"center",marginTop:24,marginBottom:12},activityTitle:{fontSize:23,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#172B4D"},activitySubtitle:{fontSize:11,fontFamily:"GoogleSansFlex_400Regular",color:"#8A96A6",marginTop:3},sendMoneyPill:{height:36,borderRadius:18,backgroundColor:"#EAF2FF",paddingHorizontal:12,flexDirection:"row",alignItems:"center",gap:6},sendMoneyPillText:{fontSize:10,fontFamily:"GoogleSansFlex_600SemiBold",color:"#2860A3"},transactionList:{gap:10},transactionItem:{backgroundColor:"#FFFFFF",borderRadius:18,borderWidth:1,borderColor:"#E1E8F0",paddingHorizontal:14,paddingVertical:8,shadowColor:"#19365A",shadowOpacity:0.035,shadowRadius:7,shadowOffset:{width:0,height:2},elevation:1},tx:{flexDirection:"row",alignItems:"center",paddingVertical:12,gap:11},txName:{fontSize:13,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#25364D",flexShrink:1},txDate:{fontSize:10,fontFamily:"GoogleSansFlex_400Regular",color:"#8794A4",marginTop:4},txAmount:{fontSize:13,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#34414D",marginLeft:8},legacyReceiptTapHint:{flexDirection:"row",alignItems:"center",alignSelf:"flex-end",gap:6,paddingTop:9,paddingBottom:7,paddingLeft:10,borderTopWidth:1,borderTopColor:"#F0F3F7"},legacyReceiptTapText:{fontSize:11,fontFamily:"GoogleSansFlex_600SemiBold",color:"#2860A3"},recTitle:{fontSize:13,fontFamily:"GoogleSansFlex_600SemiBold",fontWeight:"600",color:"#26333E"},viewAll:{fontSize:9,fontFamily:"GoogleSansFlex_400Regular",color:"#8A949C"},recRow:{gap:9,paddingBottom:18},recipient:{width:78,height:84,borderRadius:14,backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E1E7EC",alignItems:"center",justifyContent:"center"},recName:{fontSize:9,fontFamily:"GoogleSansFlex_400Regular",color:"#47535E",marginTop:6,textAlign:"center"},addRecipient:{width:78,height:84,borderRadius:14,backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E1E7EC",alignItems:"center",justifyContent:"center"},addCircle:{width:36,height:36,borderRadius:18,borderWidth:1,borderColor:"#D7DEE4",alignItems:"center",justifyContent:"center"},amountStep:{backgroundColor:"#EAF3F7",borderRadius:2,paddingTop:1,paddingBottom:20},amountStepHead:{flexDirection:"row",justifyContent:"space-between",alignItems:"center",marginBottom:10},amountStepLabel:{fontSize:13,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#1B2933"},amountStepCount:{fontSize:10,fontFamily:"GoogleSansFlex_400Regular",color:"#68757D"},amountProgressTrack:{height:4,borderRadius:2,backgroundColor:"#D4E0E5",overflow:"hidden",marginBottom:28},amountProgressFill:{height:4,width:"67%",backgroundColor:"#0798A7",borderRadius:2},recipientProfile:{alignItems:"center",marginBottom:25},recipientProfileImage:{width:58,height:58,borderRadius:29,borderWidth:2,borderColor:"#FFFFFF"},recipientProfileRing:{position:"absolute",top:-3,width:64,height:64,borderRadius:32,borderWidth:1,borderColor:"#A9C9D0"},recipientProfileName:{fontSize:20,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#17252D",marginTop:10},recipientProfileWallet:{fontSize:11,fontFamily:"GoogleSansFlex_400Regular",color:"#58666D",marginTop:3},transactionScreen:{flex:1,backgroundColor:"#EAF3F7"},transactionPage:{padding:20,paddingBottom:50},stepHead:{flexDirection:"row",justifyContent:"space-between",alignItems:"center",marginTop:3,marginBottom:10},stepLabel:{fontSize:13,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#16252D"},stepCount:{fontSize:10,fontFamily:"GoogleSansFlex_400Regular",color:"#58666D"},stepProgress:{height:4,borderRadius:2,backgroundColor:"#D5E1E5",overflow:"hidden",marginBottom:30},stepProgressSelect:{height:4,width:"34%",backgroundColor:"#078E9F"},stepProgressTwo:{height:4,width:"67%",backgroundColor:"#078E9F"},stepProgressFull:{height:4,width:"100%",backgroundColor:"#078E9F"},totalLabel:{fontSize:12,fontFamily:"GoogleSansFlex_500Medium",color:"#46555D",textAlign:"center",marginTop:4},totalAmount:{fontSize:48,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",color:"#0F2027",textAlign:"center",marginTop:5,marginBottom:25},reviewAccountCard:{backgroundColor:"#FFFFFFB8",borderRadius:17,padding:15,borderWidth:1,borderColor:"#FFFFFF"},accountRow:{flexDirection:"row",alignItems:"center",gap:10,minHeight:70},accountIcon:{width:48,height:48,borderRadius:24,borderWidth:1.5,borderColor:"#0798A7",backgroundColor:"#E7F6F7",alignItems:"center",justifyContent:"center"},reviewRecipientImage:{width:48,height:48,borderRadius:24},accountMain:{flex:1},accountMuted:{fontSize:9,fontFamily:"GoogleSansFlex_400Regular",color:"#93A0A6"},accountName:{fontSize:15,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#16252D",marginTop:2},accountNumber:{fontSize:9,fontFamily:"GoogleSansFlex_400Regular",color:"#58666D",marginTop:2},accountDivider:{height:32,justifyContent:"center",paddingLeft:4},downCircle:{width:24,height:24,borderRadius:12,backgroundColor:"#FFFFFF",alignItems:"center",justifyContent:"center",borderWidth:1,borderColor:"#D8E1E5"},reviewDetailsCard:{backgroundColor:"#FFFFFFB8",borderRadius:17,padding:15,marginTop:10,borderWidth:1,borderColor:"#FFFFFF"},confirmCheckRow:{flexDirection:"row",alignItems:"center",gap:10,marginTop:19,marginBottom:4},confirmCheck:{width:19,height:19,borderRadius:4,borderWidth:1.5,borderColor:"#0A8D9D",alignItems:"center",justifyContent:"center"},confirmCheckOn:{backgroundColor:"#0A8D9D"},confirmCheckText:{flex:1,fontSize:12,fontFamily:"GoogleSansFlex_500Medium",color:"#1E2E35",lineHeight:17},amountEntry:{height:86,alignItems:"center",justifyContent:"center",marginTop:0,marginBottom:10},amountInputLarge:{width:"100%",fontSize:58,lineHeight:68,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",color:"#D4DDE1",textAlign:"center",paddingVertical:0},amountChips:{flexDirection:"row",justifyContent:"space-between",marginBottom:20},amountChip:{width:"23%",height:40,borderRadius:9,backgroundColor:"#FFFFFFB8",alignItems:"center",justifyContent:"center",borderWidth:1,borderColor:"#FFFFFF"},amountChipText:{fontSize:13,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#17252D"},transferSpeedTitle:{fontSize:11,fontFamily:"GoogleSansFlex_500Medium",color:"#2D3B42",marginBottom:8},speedRow:{flexDirection:"row",gap:8},speedCard:{flex:1,minHeight:72,borderRadius:13,backgroundColor:"#FFFFFFB8",padding:12,flexDirection:"row",alignItems:"flex-start",gap:9,borderWidth:1,borderColor:"#FFFFFF"},speedActive:{borderColor:"#FFFFFF"},speedName:{fontSize:14,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#17252D"},speedSub:{fontSize:9,fontFamily:"GoogleSansFlex_400Regular",color:"#637078",marginTop:3},scheduleCard:{minHeight:65,borderRadius:14,backgroundColor:"#FFFFFFB8",marginTop:10,padding:12,flexDirection:"row",alignItems:"center",gap:10,borderWidth:1,borderColor:"#FFFFFF"},scheduleMain:{flex:1},schedulePill:{paddingHorizontal:12,paddingVertical:7,borderRadius:15,backgroundColor:"#D6F3F5"},schedulePillText:{fontSize:10,fontFamily:"GoogleSansFlex_700Bold",color:"#087F8D"},noteLabel:{fontSize:10,fontFamily:"GoogleSansFlex_500Medium",color:"#3D4C54",marginTop:16,marginBottom:6},largeNoteBox:{minHeight:86,borderRadius:12,backgroundColor:"#FFFFFFB8",borderWidth:1,borderColor:"#FFFFFF",padding:10},largeNoteInput:{minHeight:65,fontSize:11,fontFamily:"GoogleSansFlex_400Regular",color:"#182633",textAlignVertical:"top"},statusIcon:{width:72,height:72,borderRadius:36,backgroundColor:"#2CAF57",alignSelf:"center",alignItems:"center",justifyContent:"center",marginTop:28,borderWidth:11,borderColor:"#D4F0D9"},statusTitle:{fontSize:22,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",color:"#0F2027",textAlign:"center",marginTop:18},statusAmount:{fontSize:48,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",color:"#0F2027",textAlign:"center",marginTop:25},completedPill:{alignSelf:"center",paddingHorizontal:15,paddingVertical:6,borderRadius:16,backgroundColor:"#BDEFF4",marginTop:5},completedText:{fontSize:11,fontFamily:"GoogleSansFlex_700Bold",color:"#087F8D"},statusCard:{backgroundColor:"#FFFFFFB8",borderRadius:17,padding:15,marginTop:22,borderWidth:1,borderColor:"#FFFFFF"},statusDivider:{height:1,backgroundColor:"#E1E8EA",marginVertical:6},statusSub:{fontSize:9,fontFamily:"GoogleSansFlex_400Regular",color:"#69777D",textAlign:"right",marginTop:-10,marginBottom:4},downloadButton:{height:50,borderRadius:25,borderWidth:1.5,borderColor:"#087F8D",alignItems:"center",justifyContent:"center",flexDirection:"row",gap:7,marginTop:8},downloadText:{fontSize:12,fontFamily:"GoogleSansFlex_700Bold",color:"#087F8D"},dashboardRoot:{flex:1,backgroundColor:"#F7F7F6"},dashboardPage:{paddingHorizontal:18,paddingTop:8,paddingBottom:105},dashboardHeader:{flexDirection:"row",alignItems:"center",justifyContent:"space-between",marginBottom:18},dashboardUser:{flexDirection:"row",alignItems:"center",gap:10},dashboardAvatar:{width:42,height:42,borderRadius:21,backgroundColor:"#E5EAF0"},dashboardWelcome:{fontSize:11,fontFamily:"GoogleSansFlex_400Regular",color:"#7C8793"},dashboardName:{fontSize:15,fontFamily:"GoogleSansFlex_600SemiBold",color:"#172033",marginTop:2},dashboardBell:{width:44,height:44,borderRadius:22,backgroundColor:"#FFFFFF",alignItems:"center",justifyContent:"center",shadowOpacity:.05,shadowRadius:8,elevation:1},dashboardDot:{position:"absolute",right:10,top:8,width:8,height:8,borderRadius:4,backgroundColor:"#E53935",borderWidth:1,borderColor:"#FFFFFF"},accountTitle:{fontSize:28,fontFamily:"GoogleSansFlex_500Medium",color:"#172033",marginBottom:10},accountScroller:{paddingRight:10,gap:10},accountCard:{width:315,height:255,borderRadius:26,backgroundColor:"#FFFFFF",padding:22,shadowOpacity:.05,shadowRadius:12,elevation:1},secondaryAccountCard:{backgroundColor:"#FAFAFA"},cardTop:{flexDirection:"row",justifyContent:"space-between",alignItems:"center"},currencyPill:{flexDirection:"row",alignItems:"center",gap:7,backgroundColor:"#F5F6F7",borderRadius:18,paddingHorizontal:10,paddingVertical:7},currencyEmoji:{fontSize:18},currencyName:{fontSize:10,fontFamily:"GoogleSansFlex_500Medium",color:"#1A2432"},visaText:{fontSize:20,fontFamily:"GoogleSansFlex_900Black",fontStyle:"italic",color:"#101820"},balanceLabel:{fontSize:12,fontFamily:"GoogleSansFlex_400Regular",color:"#A1AAB5",marginTop:28},balanceLine:{flexDirection:"row",alignItems:"center",gap:10,marginTop:5},dashboardBalance:{fontSize:31,fontFamily:"GoogleSansFlex_400Regular",color:"#121B29"},balanceEye:{width:34,height:34,borderRadius:17,alignItems:"center",justifyContent:"center"},accountMeta:{flexDirection:"row",justifyContent:"space-between",marginTop:30},metaLabel:{fontSize:8,fontFamily:"GoogleSansFlex_400Regular",color:"#8C98A5"},metaValue:{fontSize:10,fontFamily:"GoogleSansFlex_500Medium",color:"#2A3442",marginTop:4},dashboardActions:{flexDirection:"row",flexWrap:"wrap",paddingTop:12,paddingBottom:18,marginHorizontal:-4},dashboardAction:{alignItems:"center",width:"25%",paddingHorizontal:4,marginBottom:18},actionCircle:{width:58,height:58,borderRadius:29,backgroundColor:"#FFFFFF",alignItems:"center",justifyContent:"center",shadowOpacity:.04,shadowRadius:7,elevation:1},actionTitle:{fontSize:11,fontFamily:"GoogleSansFlex_500Medium",color:"#172033",marginTop:7},recentHead:{flexDirection:"row",alignItems:"center",justifyContent:"space-between",marginBottom:10},recentTitle:{fontSize:20,fontFamily:"GoogleSansFlex_600SemiBold",color:"#172033"},seeAll:{fontSize:11,fontFamily:"GoogleSansFlex_500Medium",color:"#1F5EA8"},dashboardTxCard:{gap:7},dashboardTx:{minHeight:66,borderRadius:17,backgroundColor:"#FFFFFF",paddingHorizontal:12,paddingVertical:10,flexDirection:"row",alignItems:"center"},txLogo:{width:40,height:40,borderRadius:20,backgroundColor:"#2B5F9F",alignItems:"center",justifyContent:"center"},txMain:{flex:1,marginLeft:10},txTitle:{fontSize:12,fontFamily:"GoogleSansFlex_600SemiBold",color:"#172033"},txSub:{fontSize:9,fontFamily:"GoogleSansFlex_400Regular",color:"#8B96A1",marginTop:3},txRight:{alignItems:"flex-end"},dashboardTxAmount:{fontSize:11,fontFamily:"GoogleSansFlex_600SemiBold",color:"#172033"},dashboardTxDate:{fontSize:8,fontFamily:"GoogleSansFlex_400Regular",color:"#8B96A1",marginTop:4},dashboardEmpty:{padding:25,alignItems:"center",backgroundColor:"#FFFFFF",borderRadius:17},dashboardEmptyText:{fontSize:13,fontFamily:"GoogleSansFlex_600SemiBold",color:"#172033"},dashboardEmptyHint:{fontSize:10,fontFamily:"GoogleSansFlex_400Regular",color:"#8B96A1",marginTop:4},dashboardFund:{height:42,borderRadius:21,backgroundColor:"#E7EEF7",alignItems:"center",justifyContent:"center",flexDirection:"row",gap:6,marginTop:14},dashboardFundText:{fontSize:11,fontFamily:"GoogleSansFlex_600SemiBold",color:"#2860A3"},dashboardSandbox:{textAlign:"center",fontSize:8,fontFamily:"GoogleSansFlex_800ExtraBold",letterSpacing:1,color:"#A0A9B3",marginTop:10},profileRoot:{flex:1,backgroundColor:"#F7F8FA"},profilePage:{padding:20,paddingBottom:125},profileAvatar:{width:76,height:76,borderRadius:38,backgroundColor:"#E2E9F2"},profilePhotoWrap:{width:76,height:76,borderRadius:38,position:"relative"},profileCamera:{position:"absolute",right:-2,bottom:-2,width:25,height:25,borderRadius:13,backgroundColor:"#285BB7",alignItems:"center",justifyContent:"center",borderWidth:2,borderColor:"#FFFFFF"},changePhoto:{fontSize:9,fontFamily:"GoogleSansFlex_600SemiBold",color:"#2860A3",marginTop:6},profileIdentity:{flex:1},profileCard:{backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E0E7ED",borderRadius:20,padding:18,flexDirection:"row",alignItems:"center",gap:12},profileName:{fontSize:14,fontFamily:"GoogleSansFlex_800ExtraBold",color:"#26333E"},profileSub:{fontSize:10,fontFamily:"GoogleSansFlex_400Regular",color:"#7E8992",marginTop:4},profileSection:{fontSize:9,fontFamily:"GoogleSansFlex_800ExtraBold",letterSpacing:1.2,color:"#8A959D",marginTop:25,marginBottom:8},profileMenu:{backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E0E7ED",borderRadius:17,paddingHorizontal:14},profileMenuButton:{borderRadius:10},profileAccordionButton:{minHeight:54,flexDirection:"row",alignItems:"center",gap:12,borderBottomWidth:1,borderBottomColor:"#EDF0F3"},profileDetailsPanel:{backgroundColor:"#F7F9FC",borderRadius:13,paddingHorizontal:13,paddingVertical:4,marginVertical:8},profileDetailRow:{minHeight:42,flexDirection:"row",alignItems:"center",justifyContent:"space-between",borderBottomWidth:1,borderBottomColor:"#E8EDF2",gap:15},profileDetailRowLast:{minHeight:42,flexDirection:"row",alignItems:"center",justifyContent:"space-between",gap:15},profileDetailLabel:{fontSize:10,fontFamily:"GoogleSansFlex_400Regular",color:"#8A959D"},profileDetailValue:{flex:1,fontSize:10,fontFamily:"GoogleSansFlex_600SemiBold",color:"#34414D",textAlign:"right"},menu:{height:54,borderBottomWidth:1,borderBottomColor:"#EDF0F3",flexDirection:"row",alignItems:"center",gap:12},menuText:{flex:1,fontSize:12,fontFamily:"GoogleSansFlex_700Bold",color:"#35424D"},logout:{height:49,borderRadius:13,backgroundColor:"#FFF0EF",alignItems:"center",justifyContent:"center",marginTop:20},logoutText:{fontSize:12,fontFamily:"GoogleSansFlex_800ExtraBold",color:"#B43D35"},supportOverlay:{position:"absolute",top:0,left:0,right:0,bottom:0,backgroundColor:"#17203388",justifyContent:"flex-end",zIndex:60},supportSheet:{height:"78%",backgroundColor:"#F7F9FC",borderTopLeftRadius:28,borderTopRightRadius:28,paddingHorizontal:18,paddingTop:14,paddingBottom:10},supportHeader:{flexDirection:"row",alignItems:"center",justifyContent:"space-between",paddingBottom:12,borderBottomWidth:1,borderBottomColor:"#E2E8EF"},supportTitleRow:{flexDirection:"row",alignItems:"center",gap:10},supportBotIcon:{width:42,height:42,borderRadius:21,backgroundColor:"#E8F1FF",alignItems:"center",justifyContent:"center"},supportTitle:{fontSize:16,fontFamily:"GoogleSansFlex_700Bold",color:"#172033"},supportOnline:{fontSize:9,fontFamily:"GoogleSansFlex_500Medium",color:"#2C8A5A",marginTop:2},supportClose:{width:38,height:38,borderRadius:19,backgroundColor:"#FFFFFF",alignItems:"center",justifyContent:"center",borderWidth:1,borderColor:"#E1E7ED"},supportQuickRow:{height:52,alignItems:"center",gap:7,paddingVertical:7},supportChip:{height:34,backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#DCE4ED",borderRadius:17,paddingHorizontal:12,alignItems:"center",justifyContent:"center"},supportChipText:{fontSize:9,fontFamily:"GoogleSansFlex_500Medium",color:"#385B87"},supportMessages:{flex:1,minHeight:0},supportMessagesContent:{paddingTop:0,paddingBottom:12,gap:9},supportBubble:{maxWidth:"88%",paddingHorizontal:14,paddingVertical:11,borderRadius:18},supportBotBubble:{alignSelf:"flex-start",backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E1E7ED",borderBottomLeftRadius:6,shadowColor:"#172033",shadowOpacity:.03,shadowRadius:5,shadowOffset:{width:0,height:2},elevation:1},supportUserBubble:{alignSelf:"flex-end",backgroundColor:"#0B63E8",borderBottomRightRadius:6},supportBubbleText:{fontSize:11,fontFamily:"GoogleSansFlex_400Regular",lineHeight:17,color:"#34414D"},supportUserText:{color:"#FFFFFF"},supportComposer:{minHeight:52,borderRadius:27,backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#DCE4ED",flexDirection:"row",alignItems:"center",paddingLeft:15,paddingRight:6,gap:8},supportInput:{flex:1,minHeight:42,maxHeight:80,paddingVertical:10,fontSize:11,fontFamily:"GoogleSansFlex_400Regular",color:"#172033"},supportSend:{width:40,height:40,borderRadius:20,backgroundColor:"#AAB6C2",alignItems:"center",justifyContent:"center"},supportSendActive:{backgroundColor:"#0B63E8"},supportDisclaimer:{fontSize:8,fontFamily:"GoogleSansFlex_400Regular",color:"#9AA5AF",textAlign:"center",marginTop:7,marginBottom:2},receiptPage:{padding:20,paddingBottom:50},successCircle:{width:72,height:72,borderRadius:36,backgroundColor:"#3E765D",alignSelf:"center",alignItems:"center",justifyContent:"center",marginTop:35},receiptTitle:{textAlign:"center",fontSize:22,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",color:"#24313C",marginTop:15},receiptAmount:{textAlign:"center",fontSize:32,fontFamily:"GoogleSansFlex_900Black",fontWeight:"900",color:"#1E2C37",marginTop:6},receiptStatus:{textAlign:"center",fontSize:10,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",color:"#3E765D",marginTop:5},receiptCard:{backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E0E7ED",borderRadius:18,padding:16,marginTop:24},secondaryButton:{height:50,borderRadius:13,borderWidth:1,borderColor:"#D8E0E7",alignItems:"center",justifyContent:"center",marginTop:10},secondaryText:{fontSize:12,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",color:"#0B4CCB"},detailStatus:{height:45,borderRadius:13,backgroundColor:"#EAF3EE",flexDirection:"row",alignItems:"center",justifyContent:"center",gap:8,marginBottom:10},detailStatusText:{fontSize:11,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",color:"#3E765D"},overlay:{position:"absolute",top:0,left:0,right:0,bottom:0,backgroundColor:"#16233088",justifyContent:"flex-end",zIndex:50},modalOverlay:{position:"absolute",top:0,left:0,right:0,bottom:0,backgroundColor:"#14243A99",justifyContent:"flex-end",zIndex:90},modalHandle:{width:42,height:4,borderRadius:2,backgroundColor:"#D4DDE6",alignSelf:"center",marginBottom:16},modalClose:{width:38,height:38,borderRadius:19,backgroundColor:"#F4F7FA",alignItems:"center",justifyContent:"center"},qrSheet:{backgroundColor:"#F8FAFD",borderTopLeftRadius:30,borderTopRightRadius:30,paddingHorizontal:20,paddingTop:12,paddingBottom:26},qrHeader:{flexDirection:"row",alignItems:"center",justifyContent:"space-between"},qrEyebrow:{fontSize:8,fontFamily:"GoogleSansFlex_800ExtraBold",letterSpacing:1.3,color:"#6E7E91"},qrTitle:{fontSize:24,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",color:"#172B4D",marginTop:3},qrHint:{fontSize:11,fontFamily:"GoogleSansFlex_400Regular",color:"#718196",lineHeight:17,marginTop:7},qrCard:{alignSelf:"center",width:245,height:245,borderRadius:24,backgroundColor:"#FFFFFF",alignItems:"center",justifyContent:"center",marginTop:18,shadowColor:"#17346E",shadowOpacity:.08,shadowRadius:14,shadowOffset:{width:0,height:5},elevation:3},qrUnavailable:{alignItems:"center",gap:8},qrUnavailableText:{fontSize:11,fontFamily:"GoogleSansFlex_500Medium",color:"#8796A8"},qrWalletLabel:{fontSize:9,fontFamily:"GoogleSansFlex_500Medium",color:"#8796A8",textAlign:"center",marginTop:16},qrWallet:{fontSize:18,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",color:"#17346E",textAlign:"center",marginTop:4,letterSpacing:.5},qrSecure:{alignSelf:"center",flexDirection:"row",alignItems:"center",gap:6,backgroundColor:"#EAF5EF",borderRadius:14,paddingHorizontal:12,paddingVertical:7,marginTop:12},qrSecureText:{fontSize:9,fontFamily:"GoogleSansFlex_500Medium",color:"#2D7B59"},qrDone:{height:52,borderRadius:26,backgroundColor:"#0B4CCB",alignItems:"center",justifyContent:"center",marginTop:18},qrDoneText:{fontSize:12,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#FFFFFF"},scannerSheet:{backgroundColor:"#F8FAFD",borderTopLeftRadius:30,borderTopRightRadius:30,paddingHorizontal:20,paddingTop:12,paddingBottom:26},scannerHeader:{flexDirection:"row",alignItems:"center",justifyContent:"space-between"},scannerOverlay:{position:"absolute",top:0,left:0,right:0,bottom:0,backgroundColor:"#000000",zIndex:95},camera:{flex:1},scannerShade:{position:"absolute",top:0,left:0,right:0,bottom:0,alignItems:"center",justifyContent:"space-between",paddingTop:55,paddingBottom:38},scannerTop:{width:"100%",paddingHorizontal:20,flexDirection:"row",alignItems:"center",justifyContent:"space-between"},scannerTitle:{fontSize:21,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",color:"#FFFFFF"},scannerClose:{width:40,height:40,borderRadius:20,backgroundColor:"#00000066",alignItems:"center",justifyContent:"center"},scanFrame:{width:250,height:250,borderRadius:24,borderWidth:1,borderColor:"#FFFFFF66",position:"relative"},scanCornerTL:{position:"absolute",top:-2,left:-2,width:42,height:42,borderTopWidth:4,borderLeftWidth:4,borderColor:"#FFFFFF",borderTopLeftRadius:20},scanCornerTR:{position:"absolute",top:-2,right:-2,width:42,height:42,borderTopWidth:4,borderRightWidth:4,borderColor:"#FFFFFF",borderTopRightRadius:20},scanCornerBL:{position:"absolute",bottom:-2,left:-2,width:42,height:42,borderBottomWidth:4,borderLeftWidth:4,borderColor:"#FFFFFF",borderBottomLeftRadius:20},scanCornerBR:{position:"absolute",bottom:-2,right:-2,width:42,height:42,borderBottomWidth:4,borderRightWidth:4,borderColor:"#FFFFFF",borderBottomRightRadius:20},scannerHint:{fontSize:11,fontFamily:"GoogleSansFlex_500Medium",color:"#FFFFFF",textAlign:"center",paddingHorizontal:30},scannerBottom:{height:42,borderRadius:21,backgroundColor:"#00000066",paddingHorizontal:14,flexDirection:"row",alignItems:"center",gap:7},scannerBottomText:{fontSize:10,fontFamily:"GoogleSansFlex_600SemiBold",color:"#FFFFFF"},scannerCancel:{height:48,borderRadius:24,alignItems:"center",justifyContent:"center",marginTop:8},scannerCancelText:{fontSize:11,fontFamily:"GoogleSansFlex_700Bold",color:"#2860A3"},serviceSheet:{backgroundColor:"#F8FAFD",borderTopLeftRadius:30,borderTopRightRadius:30,paddingHorizontal:20,paddingTop:12,paddingBottom:26,maxHeight:"94%"},billSearch:{height:43,borderRadius:22,backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E1E8F0",flexDirection:"row",alignItems:"center",paddingHorizontal:13,gap:9,marginTop:16,marginBottom:10},billSearchInput:{flex:1,height:42,fontSize:11,fontFamily:"GoogleSansFlex_400Regular",color:"#243653"},billProviderList:{maxHeight:420},billProvider:{minHeight:59,borderRadius:15,backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E3E9EF",paddingHorizontal:11,paddingVertical:8,flexDirection:"row",alignItems:"center",gap:10,marginBottom:7},billProviderIcon:{width:36,height:36,borderRadius:18,backgroundColor:"#F0F5FA",alignItems:"center",justifyContent:"center"},billProviderName:{fontSize:11,fontFamily:"GoogleSansFlex_600SemiBold",color:"#25364D"},billProviderSub:{fontSize:8,fontFamily:"GoogleSansFlex_400Regular",color:"#8A97A7",marginTop:3},billSelectedProvider:{flexDirection:"row",alignItems:"center",gap:10,backgroundColor:"#FFFFFF",borderRadius:16,padding:12,marginTop:18,borderWidth:1,borderColor:"#E2E8F0"},billFieldLabel:{fontSize:10,fontFamily:"GoogleSansFlex_500Medium",color:"#51657D",marginTop:16,marginBottom:6},billInput:{height:48,borderRadius:13,borderWidth:1,borderColor:"#DCE4ED",backgroundColor:"#FFFFFF",paddingHorizontal:13,fontSize:12,fontFamily:"GoogleSansFlex_400Regular",color:"#263D5D"},billNotice:{flexDirection:"row",alignItems:"center",gap:8,backgroundColor:"#EAF1FA",borderRadius:12,padding:11,marginTop:14},billNoticeText:{flex:1,fontSize:9,lineHeight:14,fontFamily:"GoogleSansFlex_400Regular",color:"#456080"},billDisabled:{opacity:.45},billConfirmProvider:{flexDirection:"row",alignItems:"center",gap:10,backgroundColor:"#FFFFFF",borderRadius:16,padding:12,marginTop:18,borderWidth:1,borderColor:"#E2E8F0"},billSummary:{backgroundColor:"#FFFFFF",borderRadius:16,borderWidth:1,borderColor:"#E1E8F0",paddingHorizontal:14,paddingVertical:5,marginTop:15},billSummaryRow:{minHeight:42,flexDirection:"row",alignItems:"center",justifyContent:"space-between",gap:12,borderBottomWidth:1,borderBottomColor:"#EDF1F5"},billSummaryTotal:{borderBottomWidth:0},billSummaryLabel:{fontSize:10,fontFamily:"GoogleSansFlex_400Regular",color:"#7C8999",flex:1},billSummaryValue:{fontSize:10,fontFamily:"GoogleSansFlex_600SemiBold",color:"#2B3F59",textAlign:"right",flex:1},billSuccessIcon:{width:64,height:64,borderRadius:32,backgroundColor:"#39A86A",alignItems:"center",justifyContent:"center",alignSelf:"center",marginTop:12},billSuccessTitle:{fontSize:21,fontFamily:"GoogleSansFlex_600SemiBold",color:"#25364D",textAlign:"center",marginTop:13},billSuccessSub:{fontSize:10,lineHeight:15,fontFamily:"GoogleSansFlex_400Regular",color:"#7B899A",textAlign:"center",marginTop:7},billQuickGrid:{flexDirection:"row",justifyContent:"space-between",marginTop:18,marginBottom:16},billQuick:{width:"23%",alignItems:"center",gap:7},billQuickIcon:{width:48,height:48,borderRadius:24,backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E0E8F0",alignItems:"center",justifyContent:"center"},billQuickText:{fontSize:9,fontFamily:"GoogleSansFlex_500Medium",color:"#40536B"},billUpcomingHead:{flexDirection:"row",alignItems:"center",justifyContent:"space-between",marginBottom:10},billUpcomingTitle:{fontSize:13,fontFamily:"GoogleSansFlex_600SemiBold",color:"#25364D"},billSeeAll:{fontSize:10,fontFamily:"GoogleSansFlex_500Medium",color:"#2860A3"},serviceHeader:{flexDirection:"row",alignItems:"center",gap:11},serviceIcon:{width:46,height:46,borderRadius:15,backgroundColor:"#EAF2FF",alignItems:"center",justifyContent:"center"},serviceHeadText:{flex:1},serviceEyebrow:{fontSize:8,fontFamily:"GoogleSansFlex_800ExtraBold",letterSpacing:1.2,color:"#6E7E91"},serviceTitle:{fontSize:23,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",color:"#172B4D",marginTop:2},serviceText:{fontSize:11,fontFamily:"GoogleSansFlex_400Regular",color:"#718196",lineHeight:17,marginTop:12},serviceList:{backgroundColor:"#FFFFFF",borderRadius:19,borderWidth:1,borderColor:"#E1E8F2",marginTop:15,paddingHorizontal:13},serviceItem:{minHeight:55,flexDirection:"row",alignItems:"center",gap:10,borderBottomWidth:1,borderBottomColor:"#EDF1F5"},serviceNumber:{width:27,height:27,borderRadius:14,backgroundColor:"#EEF4FF",alignItems:"center",justifyContent:"center"},serviceNumberText:{fontSize:10,fontFamily:"GoogleSansFlex_800ExtraBold",color:"#2860A3"},serviceItemText:{flex:1,fontSize:11,fontFamily:"GoogleSansFlex_600SemiBold",color:"#344B68"},serviceStatus:{alignSelf:"center",flexDirection:"row",alignItems:"center",gap:7,marginTop:14},statusDot:{width:7,height:7,borderRadius:4,backgroundColor:"#E1A928"},serviceStatusText:{fontSize:9,fontFamily:"GoogleSansFlex_500Medium",color:"#7B8795"},sheet:{backgroundColor:"#FFFFFF",borderTopLeftRadius:24,borderTopRightRadius:24,padding:22,paddingBottom:35},sheetHead:{flexDirection:"row",justifyContent:"space-between",alignItems:"center",marginBottom:5},sheetTitle:{fontSize:20,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#1C2934"},sheetHint:{fontFamily:"GoogleSansFlex_400Regular",fontSize:10,color:"#89949D",marginBottom:18},bottom:{position:"absolute",left:12,right:12,bottom:10,height:70,borderRadius:25,backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#DCE3E9",flexDirection:"row",alignItems:"center",justifyContent:"space-around",paddingHorizontal:5,elevation:7,zIndex:20},nav:{width:54,alignItems:"center"},navText:{fontSize:8,fontFamily:"GoogleSansFlex_500Medium",fontWeight:"500",color:"#8B969F",marginTop:3},navActive:{color:"#0B63E8",fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700"},fab:{width:55,height:55,borderRadius:28,backgroundColor:"#0B4CCB",alignItems:"center",justifyContent:"center",elevation:6},receiptTapHint:{flexDirection:"row",alignItems:"center",justifyContent:"flex-end",gap:5,paddingTop:0,paddingBottom:10,borderBottomWidth:1,borderBottomColor:"#E9EDF1"},receiptTapText:{fontSize:10,fontFamily:"GoogleSansFlex_500Medium",color:"#2860A3"},actionTextDummy:{fontFamily:"GoogleSansFlex_400Regular"}
});
