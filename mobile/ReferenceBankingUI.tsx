import React,{useMemo,useState} from "react";
import {ActivityIndicator,Alert,Image,KeyboardAvoidingView,Platform,Pressable,ScrollView,StyleSheet,View} from "react-native";
import {Ionicons} from "@expo/vector-icons";
import EpayLogo from "./EpayLogo";
import {Text,TextInput} from "./Typography";
import {StatusBar} from "expo-status-bar";

type Wallet={walletNumber:string;availableBalance:number;currencyCode:string};
type Entry={transactionNumber:string;transactionType:string;amount:number;currencyCode:string;direction:string;reference:string;createdAt:string};
type Beneficiary={id:string;walletNumber:string;nickname:string;status:string;imageUrl?:string};
type Transfer={paymentNumber:string;transactionNumber:string;status:string;currencyCode:string;amount:number};
type PaymentDetail={paymentNumber:string;transactionNumber:string;status:string;channel:string;paymentMethod:string;payerType:string;payeeType:string;amount:number;feeAmount:number;taxAmount:number;totalAmount:number;currencyCode:string;reference:string;description:string;createdAt:string;completedAt:string};

const money=(n:number,c="USD")=>new Intl.NumberFormat("en-US",{style:"currency",currency:c}).format(Number(n)||0);

export default function ReferenceBankingUI({
 customer, wallet,entries,beneficiaries,busy,onSendMoney,onFundMoney,onSetPin,onLogout,onAddBeneficiary,onRemoveBeneficiary,onPaymentDetail
}:{customer:{firstName:string;lastName:string;customerNumber:string}|null;wallet:Wallet|null;entries:Entry[];beneficiaries:Beneficiary[];busy:boolean;onSendMoney:(recipient:string,amount:number,reference:string,pin:string)=>Promise<Transfer|null>;onFundMoney:(amount:number)=>Promise<boolean|void>;onSetPin:(pin:string)=>Promise<boolean|void>;onLogout:()=>void;onAddBeneficiary:(walletNumber:string,nickname:string,pin:string)=>Promise<boolean|void>;onRemoveBeneficiary:(id:string,pin:string)=>Promise<boolean|void>;onPaymentDetail:(paymentNumber:string)=>Promise<PaymentDetail|null>}){
 const [screen,setScreen]=useState<"home"|"send"|"transactions"|"profile"|"receipt"|"payment">("home");
 const [selected,setSelected]=useState<Beneficiary|null>(null);
 const [amount,setAmount]=useState("");
 const [reference,setReference]=useState("");
 const [pin,setPin]=useState("");
 const [receipt,setReceipt]=useState<Transfer|null>(null);
 const [detail,setDetail]=useState<PaymentDetail|null>(null);
 const [sheet,setSheet]=useState<"add"|"fund"|"pin"|"remove"|null>(null);
 const [beneficiaryWallet,setBeneficiaryWallet]=useState("");
 const [beneficiaryName,setBeneficiaryName]=useState("");
 const [sheetPin,setSheetPin]=useState("");
 const [fundAmount,setFundAmount]=useState("");

 const sorted=useMemo(()=>beneficiaries.filter(b=>b.status==="ACTIVE"),[beneficiaries]);
 const numericAmount=Number(amount);
 const canContinue=!!selected&&Number.isFinite(numericAmount)&&numericAmount>0&&numericAmount<=(wallet?.availableBalance||0);

 const goHome=()=>{setScreen("home");setSelected(null);setAmount("");setReference("");setPin("");setReceipt(null);setDetail(null)};
 const submitPayment=async()=>{
  if(!selected||!canContinue||pin.length<4)return;
  const result=await onSendMoney(selected.walletNumber,numericAmount,reference.trim(),pin);
  if(result){setReceipt(result);setScreen("receipt");setPin("")}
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

 return <View style={s.root}><StatusBar style={screen==="home"?"light":"dark"}/>
  {screen==="home"&&<Home customer={customer} wallet={wallet} entries={entries} onSend={()=>setScreen("send")} onFund={()=>{setFundAmount("100");setSheet("fund")}} onReceive={()=>Alert.alert("Receive money",wallet?"Your e-Pay wallet number is\n\n"+wallet.walletNumber:"Wallet is not available.")} onTransactions={()=>setScreen("transactions")}/>}
  {screen==="send"&&<SendFlow wallet={wallet} beneficiaries={sorted} selected={selected} setSelected={setSelected} amount={amount} setAmount={setAmount} reference={reference} setReference={setReference} pin={pin} setPin={setPin} canContinue={canContinue} busy={busy} onBack={goHome} onAdd={()=>setSheet("add")} onContinue={()=>setScreen("payment")} onSubmit={submitPayment} onRemove={(id)=>{setSelected(sorted.find(x=>x.id===id)||null);setSheet("remove")}}/>}
  {screen==="transactions"&&<Transactions entries={entries} beneficiaries={sorted} onBack={goHome} onSend={()=>setScreen("send")}/>}
  {screen==="profile"&&<Profile wallet={wallet} onBack={goHome} onLogout={onLogout} onSetPin={()=>setSheet("pin")}/>}
  {screen==="receipt"&&receipt&&<Receipt receipt={receipt} onHome={goHome} onDetails={()=>openDetail(receipt.paymentNumber)}/>}
  {screen==="payment"&&detail&&<PaymentDetailView detail={detail} onBack={()=>setScreen("receipt")}/>}
  {screen!=="send"&&screen!=="receipt"&&screen!=="payment"&&<Bottom tab={screen==="transactions"?"wallet":screen==="profile"?"profile":"home"} go={(x)=>{if(x==="home")setScreen("home");if(x==="wallet")setScreen("transactions");if(x==="profile")setScreen("profile");if(x==="pay")setScreen("send")}}/>}
  {sheet==="add"&&<Sheet title="Add beneficiary" onClose={()=>{setSheet(null);setSheetPin("")}}><Text style={s.sheetHint}>Save another e-Pay wallet for faster, safer transfers.</Text><Field label="Wallet number" value={beneficiaryWallet} onChangeText={setBeneficiaryWallet} placeholder="EPY-..." autoCapitalize="characters"/><Field label="Nickname" value={beneficiaryName} onChangeText={setBeneficiaryName} placeholder="e.g. Family"/><Field label="Transaction PIN" value={sheetPin} onChangeText={setSheetPin} placeholder="••••" secure keyboardType="number-pad"/><Primary title="Save beneficiary" busy={busy} disabled={!beneficiaryWallet.trim()||!beneficiaryName.trim()||sheetPin.length<4} onPress={add}/></Sheet>}
  {sheet==="remove"&&<Sheet title="Remove beneficiary" onClose={()=>{setSheet(null);setSheetPin("")}}><Text style={s.sheetHint}>This will deactivate the saved beneficiary. Your transaction history is not changed.</Text><Field label="Transaction PIN" value={sheetPin} onChangeText={setSheetPin} placeholder="••••" secure keyboardType="number-pad"/><Primary title="Remove beneficiary" busy={busy} disabled={sheetPin.length<4} onPress={()=>selected&&remove(selected.id)}/></Sheet>}
  {sheet==="fund"&&<Sheet title="Add sandbox funds" onClose={()=>setSheet(null)}><Text style={s.sheetHint}>Controlled USD funding only. This does not move real money.</Text><Field label="Amount" value={fundAmount} onChangeText={setFundAmount} placeholder="100.00" keyboardType="decimal-pad"/><Primary title="Add funds" busy={busy} disabled={!fundAmount} onPress={fund}/></Sheet>}
  {sheet==="pin"&&<Sheet title="Set transaction PIN" onClose={()=>setSheet(null)}><Text style={s.sheetHint}>Use 4–6 digits. The PIN is required for wallet transfers and beneficiary changes.</Text><Field label="Transaction PIN" value={sheetPin} onChangeText={setSheetPin} placeholder="••••" secure keyboardType="number-pad"/><Primary title="Set PIN" busy={busy} disabled={sheetPin.length<4} onPress={async()=>{const ok=await onSetPin(sheetPin);if(ok){setSheet(null);setSheetPin("");Alert.alert("Security","Transaction PIN set successfully.")}}}/></Sheet>}
 </View>;
}

function Home({customer,wallet,entries,onSend,onFund,onReceive,onTransactions}:{customer:{firstName:string;lastName:string}|null;wallet:Wallet|null;entries:Entry[];onSend:()=>void;onFund:()=>void;onReceive:()=>void;onTransactions:()=>void}){
 return <ScrollView showsVerticalScrollIndicator={false} contentContainerStyle={s.home}>
  <View style={s.homeHeader}>
   <View style={s.welcomeRow}><Avatar initials="EP"/><View style={s.welcomeText}><Text style={s.welcomeSmall}>Welcome back</Text><Text style={s.welcomeName}>{customer?.firstName ? customer.firstName+" "+(customer.lastName||"") : "e-Pay Customer"}</Text></View></View>
   <Pressable style={s.notificationButton} onPress={()=>Alert.alert("Notifications","No new notifications.")}><Ionicons name="notifications-outline" size={21} color="#17346E"/><View style={s.notificationDot}/></Pressable>
  </View>
  <View style={s.balanceCard}>
   <View style={s.balanceHeader}><Text style={s.balanceCardLabel}>Available Balance</Text><Ionicons name="eye-off-outline" size={19} color="#FFFFFF"/></View>
   <Text style={s.balanceAmount}>{wallet?money(wallet.availableBalance,wallet.currencyCode):"—"}</Text>
   <View style={s.walletLoading}><Ionicons name="wallet-outline" size={17} color="#FFFFFF"/><Text style={s.walletLoadingText}>{wallet?.walletNumber||"Wallet loading..."}</Text><Ionicons name="chevron-forward" size={17} color="#FFFFFF"/></View>
  </View>
  <View style={s.quickCard}>
   <Quick icon="paper-plane-outline" title="Send" onPress={onSend}/><Quick icon="download-outline" title="Receive" onPress={onReceive}/><Quick icon="scan-outline" title="Scan" onPress={()=>Alert.alert("QR","QR payments will be connected to the QR payment domain.")}/><Quick icon="ellipsis-horizontal" title="More" onPress={()=>Alert.alert("More","More e-Pay services will appear here.")}/>
  </View>
  <View style={s.testBanner}>
   <View style={s.testBannerIcon}><Ionicons name="flask-outline" size={18} color="#0B4CCB"/></View>
   <View style={s.testBannerMain}>
    <Text style={s.testBannerTitle}>Sandbox wallet ready</Text>
    <Text style={s.testBannerText}>Add test USD funds, set your transaction PIN, then send money to another e-Pay wallet.</Text>
   </View>
   <Ionicons name="chevron-forward" size={18} color="#0B4CCB"/>
  </View>
  <View style={s.promo}><View style={s.promoIcon}><Ionicons name="shield-checkmark-outline" size={21} color="#FFFFFF"/></View><View style={s.promoMain}><Text style={s.promoTitle}>Faster, safer payments</Text><Text style={s.promoText}>Send money, pay bills and more{"\n"}with e-pay.</Text></View><Ionicons name="chevron-forward" size={20} color="#1D477D"/></View>
  <View style={s.sectionHead}><Text style={s.section}>Quick Actions</Text><Text style={s.see}>See All</Text></View>
  <View style={s.actionGrid}>
   <Action icon="phone-portrait-outline" title="Airtime" onPress={()=>Alert.alert("Coming soon","Airtime services will be connected to the airtime domain.")}/><Action icon="wifi-outline" title="Data" onPress={()=>Alert.alert("Coming soon","Data services will be connected to the airtime domain.")}/><Action icon="document-text-outline" title="Pay Bills" onPress={()=>Alert.alert("Coming soon","Bill payments will be connected to the biller domain.")}/><Action icon="qr-code-outline" title="QR Pay" onPress={()=>Alert.alert("Coming soon","QR payments will be connected to the payments domain.")}/>
   <Action icon="paper-plane-outline" title="Send Money" onPress={onSend}/><Action icon="download-outline" title="Receive" onPress={onReceive}/><Action icon="time-outline" title="History" onPress={onTransactions}/><Action icon="ellipsis-horizontal" title="More" onPress={()=>Alert.alert("More","More e-Pay services will appear here.")}/>
  </View>
  <View style={s.sectionHead}><Text style={s.section}>Recent transactions</Text><Pressable onPress={onTransactions}><Text style={s.see}>See All</Text></Pressable></View>
  <View style={s.txCard}>{entries.slice(0,5).map((x,i)=><Tx key={x.transactionNumber+i} item={x}/>)}{!entries.length&&<View style={s.empty}><Text style={s.emptyText}>No transactions yet</Text><Text style={s.emptyHint}>Your transactions will appear here.</Text></View>}</View>
  <Pressable style={s.fundShortcut} onPress={onFund}><Ionicons name="add-circle-outline" size={18} color="#0B4CCB"/><Text style={s.fundShortcutText}>Add sandbox funds</Text></Pressable>
  <Text style={s.sandbox}>SANDBOX · NO REAL MONEY MOVEMENT</Text>
 </ScrollView>;
}
function SendFlow({wallet,beneficiaries,selected,setSelected,amount,setAmount,reference,setReference,pin,setPin,canContinue,busy,onBack,onAdd,onContinue,onSubmit,onRemove}:{wallet:Wallet|null;beneficiaries:Beneficiary[];selected:Beneficiary|null;setSelected:(b:Beneficiary)=>void;amount:string;setAmount:(v:string)=>void;reference:string;setReference:(v:string)=>void;pin:string;setPin:(v:string)=>void;canContinue:boolean;busy:boolean;onBack:()=>void;onAdd:()=>void;onContinue:()=>void;onSubmit:()=>void;onRemove:(id:string)=>void}){
 const [review,setReview]=useState(false);
 if(review)return <KeyboardAvoidingView style={s.flex} behavior={Platform.OS==="ios"?"padding":undefined}>
  <ScrollView contentContainerStyle={s.sendPage} showsVerticalScrollIndicator={false}>
   <PageHead title="Send Money" onBack={()=>setReview(false)}/>
   <EpayLogo width={205} height={82} style={s.sendLogo}/>
   <View style={s.confirmCard}>
    <Text style={s.muted}>You are sending</Text>
    <Text style={s.confirmAmount}>{money(Number(amount))}</Text>
    <Text style={s.confirmTo}>{selected?.nickname||"Recipient"}</Text>
    <Text style={s.confirmWallet}>{selected?.walletNumber}</Text>
    <View style={s.divider}/><Line a="Reference" b={reference.trim()||"Personal transfer"}/><Line a="Fee" b="$0.00"/><Line a="Total" b={money(Number(amount))} strong/>
   </View>
   <Text style={s.section}>Transaction PIN</Text>
   <Text style={s.sheetHint}>Enter your PIN to authorize this payment.</Text>
   <TextInput style={s.pinInput} value={pin} onChangeText={setPin} placeholder="••••" placeholderTextColor="#9AA4AD" secureTextEntry keyboardType="number-pad" maxLength={6}/>
   <Primary title="Confirm & Pay" busy={busy} disabled={pin.length<4} onPress={onSubmit}/>
  </ScrollView>
 </KeyboardAvoidingView>;

 return <ScrollView showsVerticalScrollIndicator={false} contentContainerStyle={s.sendPage}>
  <PageHead title="Send Money" onBack={onBack}/>
  <EpayLogo width={205} height={82} style={s.sendLogo}/>
  <Text style={s.section}>Recipient</Text>
  <View style={s.recipientInputCard}>
   <Ionicons name="person-outline" size={19} color="#73839A"/>
   <View style={s.recipientInputMain}>
    <Text style={s.recipientInputLabel}>{selected?.nickname||"Saved e-Pay recipient"}</Text>
    <Text style={s.recipientInputValue}>{selected?.walletNumber||"Select a recipient below"}</Text>
   </View>
   <View style={s.scanBox}><Ionicons name="scan-outline" size={20} color="#173D82"/></View>
  </View>
  <View style={s.sectionHeadSend}><Text style={s.section}>Saved recipients</Text><Pressable onPress={onAdd}><Text style={s.see}>Add new</Text></Pressable></View>
  <View style={s.recipientCard}>
   {beneficiaries.map(b=><Pressable key={b.id} style={[s.beneficiary,selected?.id===b.id&&s.beneficiaryActive]} onPress={()=>setSelected(b)}>
    <Avatar initials={initials(b.nickname)}/><View style={s.benMain}><Text style={s.benName}>{b.nickname}</Text><Text style={s.benWallet}>{b.walletNumber}</Text></View>
    {selected?.id===b.id&&<Ionicons name="checkmark-circle" size={21} color="#0B63E8"/>}
    <Pressable style={s.benRemove} onPress={(e)=>{e.stopPropagation();onRemove(b.id)}}><Ionicons name="ellipsis-horizontal" size={17} color="#8A959D"/></Pressable>
   </Pressable>)}
   {!beneficiaries.length&&<Text style={s.emptySmall}>No saved beneficiaries yet. Add one to send money.</Text>}
  </View>
  <Text style={s.section}>Amount</Text>
  <View style={s.amountStep}>
   <View style={s.amountStepHead}><Text style={s.amountStepLabel}>Enter Amount</Text><Text style={s.amountStepCount}>Step 2 of 3</Text></View>
   <View style={s.amountProgressTrack}><View style={s.amountProgressFill}/></View>
   {selected&&<RecipientProfile beneficiary={selected}/>}
   <View style={s.amountRow}>
    <View style={s.currencyBox}><Text style={s.currencyFlag}>$</Text><Text style={s.currencyText}>USD</Text><Ionicons name="chevron-down" size={15} color="#5F6D79"/></View>
    <TextInput style={s.amountInput} value={amount} onChangeText={setAmount} placeholder="$100.00" placeholderTextColor="#A0AABA" keyboardType="decimal-pad"/>
   </View>
  </View>
  <Text style={s.section}>Notes (optional)</Text>
  <View style={s.noteBox}><Ionicons name="document-text-outline" size={18} color="#73839A"/><TextInput style={s.noteInput} value={reference} onChangeText={setReference} placeholder="Add a note" placeholderTextColor="#9AA4AD" maxLength={80}/></View>
  <Text style={s.available}>Available now: {wallet?money(wallet.availableBalance,wallet.currencyCode):"—"}</Text>
  <Primary title="Continue" busy={busy} disabled={!canContinue||!selected} onPress={()=>{setPin("");setReview(true)}}/>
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

function Transactions({entries,beneficiaries,onBack,onSend}:{entries:Entry[];beneficiaries:Beneficiary[];onBack:()=>void;onSend:()=>void}){
 return <ScrollView showsVerticalScrollIndicator={false} contentContainerStyle={s.transactions}>
  <PageHead title="Transactions" onBack={onBack}/>
  <View style={s.sectionHead}><Text style={s.recTitle}>Recent Recipients</Text><Text style={s.viewAll}>{beneficiaries.length?"View All":""}</Text></View>
  <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={s.recRow}>
   {beneficiaries.slice(0,6).map(b=><View key={b.id} style={s.recipient}><Avatar initials={initials(b.nickname)}/><Text style={s.recName} numberOfLines={1}>{b.nickname}</Text></View>)}
   <Pressable style={s.addRecipient} onPress={onSend}><View style={s.addCircle}><Ionicons name="add" size={20} color="#3F5D90"/></View><Text style={s.recName}>Send Money</Text></Pressable>
  </ScrollView>
  <View style={s.sectionHead}><Text style={s.section}>Activity</Text><Pressable onPress={onSend}><Text style={s.see}>Send money</Text></Pressable></View>
  <View style={s.txCard}>{entries.map((x,i)=><Tx key={x.transactionNumber+i} item={x}/>)}{!entries.length&&<View style={s.empty}><Text style={s.emptyText}>No transactions yet</Text></View>}</View>
 </ScrollView>;
}
function Profile({wallet,onBack,onLogout,onSetPin}:{wallet:Wallet|null;onBack:()=>void;onLogout:()=>void;onSetPin:()=>void}){
 return <ScrollView contentContainerStyle={s.profilePage}><PageHead title="Profile" onBack={onBack}/><View style={s.profileCard}><Avatar initials="EP"/><View><Text style={s.profileName}>e-Pay Customer</Text><Text style={s.profileSub}>{wallet?.walletNumber||"Wallet"}</Text></View></View><Text style={s.profileSection}>ACCOUNT & SECURITY</Text><View style={s.profileMenu}><Menu title="Personal details" icon="person-outline"/><Pressable onPress={onSetPin}><Menu title="Transaction PIN" icon="shield-checkmark-outline"/></Pressable><Menu title="Statements" icon="document-text-outline"/><Menu title="Help & support" icon="help-circle-outline"/></View><Pressable style={s.logout} onPress={onLogout}><Text style={s.logoutText}>Log out</Text></Pressable></ScrollView>;
}

function Receipt({receipt,onHome,onDetails}:{receipt:Transfer;onHome:()=>void;onDetails:()=>void}){
 return <ScrollView contentContainerStyle={s.receiptPage}><View style={s.successCircle}><Ionicons name="checkmark" size={38} color="#fff"/></View><Text style={s.receiptTitle}>Payment sent</Text><Text style={s.receiptAmount}>{money(receipt.amount,receipt.currencyCode)}</Text><Text style={s.receiptStatus}>{receipt.status}</Text><View style={s.receiptCard}><Line a="Payment number" b={receipt.paymentNumber}/><Line a="Transaction" b={receipt.transactionNumber}/><Line a="Currency" b={receipt.currencyCode}/><Line a="Amount" b={money(receipt.amount,receipt.currencyCode)} strong/></View><Primary title="View payment details" onPress={onDetails}/><Pressable style={s.secondaryButton} onPress={onHome}><Text style={s.secondaryText}>Back to wallet</Text></Pressable></ScrollView>;
}

function PaymentDetailView({detail,onBack}:{detail:PaymentDetail;onBack:()=>void}){
 return <ScrollView contentContainerStyle={s.receiptPage}><PageHead title="Payment details" onBack={onBack}/><View style={s.detailStatus}><Ionicons name="checkmark-circle" size={22} color="#3E765D"/><Text style={s.detailStatusText}>{detail.status}</Text></View><View style={s.receiptCard}><Line a="Payment number" b={detail.paymentNumber}/><Line a="Transaction" b={detail.transactionNumber}/><Line a="Amount" b={money(detail.amount,detail.currencyCode)} strong/><Line a="Fee" b={money(detail.feeAmount,detail.currencyCode)}/><Line a="Tax" b={money(detail.taxAmount,detail.currencyCode)}/><Line a="Total" b={money(detail.totalAmount,detail.currencyCode)} strong/><Line a="Method" b={detail.paymentMethod}/><Line a="Reference" b={detail.reference||"—"}/><Line a="Created" b={formatDate(detail.createdAt)}/><Line a="Completed" b={formatDate(detail.completedAt)}/></View></ScrollView>;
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
function Bottom({tab,go}:{tab:string;go:(x:string)=>void}){return <View style={s.bottom}><Nav icon="home" text="Home" active={tab==="home"} onPress={()=>go("home")}/><Nav icon="wallet-outline" text="Transactions" active={tab==="wallet"} onPress={()=>go("wallet")}/><Pressable style={s.fab} onPress={()=>go("pay")}><Ionicons name="scan-outline" size={25} color="#fff"/></Pressable><Nav icon="card-outline" text="Cards" onPress={()=>Alert.alert("Cards","Card services will be enabled through the card domain.")}/><Nav icon="person-outline" text="Profile" active={tab==="profile"} onPress={()=>go("profile")}/></View>}
function Nav({icon,text,active,onPress}:{icon:any;text:string;active?:boolean;onPress:()=>void}){return <Pressable style={s.nav} onPress={onPress}><Ionicons name={icon} size={19} color={active?"#3F5D90":"#8B969F"}/><Text style={[s.navText,active&&s.navActive]}>{text}</Text></Pressable>}

const s=StyleSheet.create({
 root:{flex:1,backgroundColor:"#F5F8FC"},flex:{flex:1},home:{paddingBottom:115,paddingTop:8},homeHeader:{marginHorizontal:20,marginBottom:15,flexDirection:"row",justifyContent:"space-between",alignItems:"center"},welcomeRow:{flexDirection:"row",alignItems:"center",gap:11},welcomeText:{justifyContent:"center"},welcomeSmall:{fontSize:11,fontFamily:"GoogleSansFlex_400Regular",color:"#7D8EA8"},welcomeName:{fontSize:18,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#172B4D",marginTop:2},notificationButton:{width:44,height:44,borderRadius:22,backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E1E8F2",alignItems:"center",justifyContent:"center",shadowColor:"#17346E",shadowOpacity:.08,shadowRadius:10,shadowOffset:{width:0,height:4},elevation:3},notificationDot:{position:"absolute",right:10,top:9,width:7,height:7,borderRadius:4,backgroundColor:"#E53935",borderWidth:1,borderColor:"#FFFFFF"},balanceCard:{marginHorizontal:20,borderRadius:23,backgroundColor:"#0B63E8",padding:19,shadowColor:"#0B63E8",shadowOpacity:.22,shadowRadius:16,shadowOffset:{width:0,height:8},elevation:6},balanceHeader:{flexDirection:"row",justifyContent:"space-between",alignItems:"center"},balanceCardLabel:{fontSize:12,fontFamily:"GoogleSansFlex_500Medium",color:"#DCE9FF"},balanceAmount:{fontSize:36,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",color:"#FFFFFF",marginTop:8,letterSpacing:-.8},walletLoading:{height:38,borderRadius:19,backgroundColor:"#FFFFFF22",flexDirection:"row",alignItems:"center",paddingHorizontal:13,marginTop:14,gap:8},walletLoadingText:{flex:1,fontSize:10,fontFamily:"GoogleSansFlex_500Medium",color:"#FFFFFF"},quickCard:{marginHorizontal:20,marginTop:13,borderRadius:22,backgroundColor:"#123F82",paddingHorizontal:14,paddingVertical:16,flexDirection:"row",justifyContent:"space-between"},quick:{width:"22%",alignItems:"center"},quickIcon:{width:49,height:49,borderRadius:16,backgroundColor:"#2E70E8",alignItems:"center",justifyContent:"center",shadowColor:"#061B3B",shadowOpacity:.14,shadowRadius:7,shadowOffset:{width:0,height:3},elevation:3},quickText:{fontSize:10,fontFamily:"GoogleSansFlex_600SemiBold",fontWeight:"600",color:"#FFFFFF",marginTop:7},hero:{backgroundColor:"#123F82",paddingHorizontal:20,paddingTop:16,paddingBottom:22,borderBottomLeftRadius:28,borderBottomRightRadius:28},heroTop:{flexDirection:"row",justifyContent:"space-between",alignItems:"center"},heroActions:{flexDirection:"row",alignItems:"center",gap:9},heroBell:{width:38,height:38,borderRadius:19,backgroundColor:"#FFFFFF22",alignItems:"center",justifyContent:"center"},hello:{fontSize:22,fontFamily:"GoogleSansFlex_500Medium",fontWeight:"500",color:"#FFFFFF",marginTop:13},accountPill:{alignSelf:"flex-start",flexDirection:"row",alignItems:"center",gap:5,backgroundColor:"#FFFFFF18",borderWidth:1,borderColor:"#FFFFFF25",borderRadius:15,paddingHorizontal:10,paddingVertical:5,marginTop:7},accountText:{fontSize:9,fontFamily:"GoogleSansFlex_500Medium",fontWeight:"500",color:"#DCE9FF"},balance:{backgroundColor:"#FFFFFF",borderRadius:20,padding:17,marginTop:17,shadowColor:"#081D3B",shadowOpacity:.13,shadowRadius:12,shadowOffset:{width:0,height:5},elevation:4},balanceTop:{flexDirection:"row",justifyContent:"space-between",alignItems:"center"},balanceLabel:{flexDirection:"row",alignItems:"center",gap:7},balanceLabelText:{fontSize:11,fontFamily:"GoogleSansFlex_500Medium",fontWeight:"500",color:"#53616D"},amount:{fontSize:31,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#142A4D",marginTop:9,letterSpacing:-.5},walletRef:{fontFamily:"GoogleSansFlex_400Regular",fontSize:9,color:"#8A98A9",marginTop:4},quickRow:{flexDirection:"row",justifyContent:"space-between",marginTop:19},quick:{width:"23%",alignItems:"center"},quickIcon:{width:49,height:49,borderRadius:17,backgroundColor:"#0B63E8",alignItems:"center",justifyContent:"center",shadowColor:"#0B63E8",shadowOpacity:.2,shadowRadius:8,shadowOffset:{width:0,height:3},elevation:3},quickText:{fontSize:9,fontFamily:"GoogleSansFlex_600SemiBold",fontWeight:"600",color:"#FFFFFF",marginTop:7},testBanner:{marginTop:12,backgroundColor:"#EEF5FF",borderWidth:1,borderColor:"#D8E7FF",borderRadius:17,padding:13,flexDirection:"row",alignItems:"center",gap:10},testBannerIcon:{width:38,height:38,borderRadius:12,backgroundColor:"#FFFFFF",alignItems:"center",justifyContent:"center"},testBannerMain:{flex:1},testBannerTitle:{fontSize:11,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",color:"#17346E"},testBannerText:{fontSize:9,fontFamily:"GoogleSansFlex_400Regular",color:"#63758D",lineHeight:14,marginTop:3},promo:{marginHorizontal:20,marginTop:15,borderRadius:18,backgroundColor:"#EAF2FF",padding:14,flexDirection:"row",alignItems:"center"},promoIcon:{width:38,height:38,borderRadius:19,backgroundColor:"#0B63E8",alignItems:"center",justifyContent:"center"},promoMain:{flex:1,marginLeft:11},promoTitle:{fontSize:12,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#142A4D"},promoText:{fontSize:9,fontFamily:"GoogleSansFlex_400Regular",color:"#6E82A0",marginTop:3,lineHeight:14},section:{fontSize:18,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#172B4D",marginTop:22,marginBottom:10},actionGrid:{marginHorizontal:20,flexDirection:"row",flexWrap:"wrap",justifyContent:"space-between",rowGap:13},action:{width:"23.2%",alignItems:"center"},actionIcon:{width:58,height:58,borderRadius:18,backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E0E8F2",alignItems:"center",justifyContent:"center",shadowColor:"#17346E",shadowOpacity:.06,shadowRadius:8,shadowOffset:{width:0,height:3},elevation:2},actionText:{fontSize:9,fontFamily:"GoogleSansFlex_500Medium",fontWeight:"500",color:"#43566F",marginTop:7,textAlign:"center"},sectionHead:{flexDirection:"row",justifyContent:"space-between",alignItems:"center",marginHorizontal:20,marginTop:24,marginBottom:10},see:{fontSize:10,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#0B4CCB"},txCard:{marginHorizontal:20,backgroundColor:"#FFFFFF",borderRadius:19,borderWidth:1,borderColor:"#E0E7ED",paddingHorizontal:14},tx:{flexDirection:"row",alignItems:"center",paddingVertical:13,borderBottomWidth:1,borderBottomColor:"#E9EDF1",gap:10},txMain:{flex:1},txName:{fontSize:11,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#34414D"},txDate:{fontSize:9,fontFamily:"GoogleSansFlex_400Regular",color:"#8A959E",marginTop:3},txAmount:{fontSize:11,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#37444F"},credit:{color:"#2E8152"},empty:{paddingVertical:30,alignItems:"center"},emptyText:{fontSize:12,fontFamily:"GoogleSansFlex_500Medium",color:"#65758B"},emptyHint:{fontSize:10,fontFamily:"GoogleSansFlex_400Regular",color:"#9AA8B8",marginTop:5},sandbox:{textAlign:"center",fontSize:8,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",letterSpacing:1.1,color:"#9AA4AB",marginTop:18},fundShortcut:{alignSelf:"center",flexDirection:"row",alignItems:"center",gap:6,paddingVertical:12},fundShortcutText:{fontSize:10,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#0B4CCB"},avatar:{width:40,height:40,borderRadius:14,backgroundColor:"#DCE5EF",alignItems:"center",justifyContent:"center"},avatarCredit:{backgroundColor:"#DCEBE4"},avatarLight:{backgroundColor:"#FFFFFF20",borderWidth:1,borderColor:"#FFFFFF40"},avatarText:{fontSize:10,fontFamily:"GoogleSansFlex_900Black",fontWeight:"900",color:"#4A6077"},avatarTextLight:{color:"#FFFFFF"},sendPage:{padding:20,paddingBottom:110},sendLogo:{alignSelf:"center",marginTop:6,marginBottom:6},sectionHeadSend:{flexDirection:"row",justifyContent:"space-between",alignItems:"center",marginTop:3},recipientInputCard:{height:58,borderWidth:1,borderColor:"#DCE3E8",borderRadius:13,backgroundColor:"#FFFFFF",paddingHorizontal:13,flexDirection:"row",alignItems:"center",gap:10},recipientInputMain:{flex:1},recipientInputLabel:{fontSize:11,fontFamily:"GoogleSansFlex_600SemiBold",fontWeight:"600",color:"#52616D"},recipientInputValue:{fontSize:9,fontFamily:"GoogleSansFlex_400Regular",color:"#89949D",marginTop:3},scanBox:{width:36,height:36,borderRadius:10,backgroundColor:"#EEF4FF",alignItems:"center",justifyContent:"center"},amountRow:{height:60,borderWidth:1,borderColor:"#DCE3E8",borderRadius:13,backgroundColor:"#FFFFFF",flexDirection:"row",alignItems:"center",overflow:"hidden"},currencyBox:{height:"100%",paddingHorizontal:13,flexDirection:"row",alignItems:"center",gap:7,borderRightWidth:1,borderRightColor:"#E2E8EF"},currencyFlag:{width:24,height:24,borderRadius:12,backgroundColor:"#E8F0FF",textAlign:"center",textAlignVertical:"center",fontSize:12,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#0B4CCB"},currencyText:{fontSize:12,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#24364C"},amountInput:{flex:1,height:58,paddingHorizontal:14,fontSize:22,fontFamily:"GoogleSansFlex_500Medium",fontWeight:"500",color:"#1C2D45"},noteBox:{height:58,borderWidth:1,borderColor:"#DCE3E8",borderRadius:13,backgroundColor:"#FFFFFF",paddingHorizontal:13,flexDirection:"row",alignItems:"center",gap:10},noteInput:{flex:1,height:56,paddingHorizontal:0,fontSize:12,fontFamily:"GoogleSansFlex_400Regular",color:"#182633"},pageHead:{height:48,flexDirection:"row",alignItems:"center",justifyContent:"space-between",marginBottom:8},back:{width:40,height:40,borderRadius:12,backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E0E7ED",alignItems:"center",justifyContent:"center"},pageTitle:{fontSize:20,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#24313C"},recipientCard:{backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E0E7ED",borderRadius:18,paddingHorizontal:14},beneficiary:{minHeight:66,borderBottomWidth:1,borderBottomColor:"#EDF0F3",flexDirection:"row",alignItems:"center",gap:10},beneficiaryActive:{backgroundColor:"#F0F4F9"},benMain:{flex:1},benName:{fontSize:11,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#35424D"},benWallet:{fontFamily:"GoogleSansFlex_400Regular",fontSize:9,color:"#89949D",marginTop:4},benRemove:{width:30,height:30,alignItems:"center",justifyContent:"center"},addBeneficiary:{height:55,flexDirection:"row",alignItems:"center",gap:8},addText:{fontSize:11,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#0B4CCB"},emptySmall:{fontFamily:"GoogleSansFlex_400Regular",fontSize:10,color:"#8A959D",paddingVertical:15},formCard:{backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E0E7ED",borderRadius:18,padding:15},available:{fontFamily:"GoogleSansFlex_400Regular",fontSize:9,color:"#7E8992",marginTop:3},field:{marginBottom:13},fieldLabel:{fontSize:10,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#596772",marginBottom:6},input:{height:48,borderWidth:1,borderColor:"#DCE3E8",borderRadius:12,backgroundColor:"#FFFFFF",paddingHorizontal:13,fontSize:13,color:"#182633"},pinInput:{height:58,borderWidth:1,borderColor:"#DCE3E8",borderRadius:14,backgroundColor:"#FFFFFF",textAlign:"center",fontSize:22,letterSpacing:7,color:"#182633",marginBottom:14},primary:{height:50,borderRadius:13,backgroundColor:"#0B4CCB",alignItems:"center",justifyContent:"center",marginTop:14},primaryDisabled:{opacity:.45},primaryText:{fontSize:12,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#fff"},confirmCard:{backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E0E7ED",borderRadius:20,padding:20},muted:{fontFamily:"GoogleSansFlex_400Regular",fontSize:10,color:"#89949D"},confirmAmount:{fontSize:31,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",color:"#1E2C37",marginTop:7},confirmTo:{fontSize:13,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#35424D",marginTop:15},confirmWallet:{fontFamily:"GoogleSansFlex_400Regular",fontSize:10,color:"#89949D",marginTop:4},divider:{height:1,backgroundColor:"#E7ECF0",marginVertical:15},line:{minHeight:35,flexDirection:"row",alignItems:"center",justifyContent:"space-between",gap:15},lineA:{fontFamily:"GoogleSansFlex_400Regular",fontSize:10,color:"#7D8992"},lineB:{fontSize:10,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#34414C",maxWidth:"62%",textAlign:"right"},strong:{fontSize:12,fontFamily:"GoogleSansFlex_900Black",fontWeight:"900",color:"#26333E"},transactions:{padding:20,paddingBottom:105},recTitle:{fontSize:13,fontFamily:"GoogleSansFlex_600SemiBold",fontWeight:"600",color:"#26333E"},viewAll:{fontSize:9,fontFamily:"GoogleSansFlex_400Regular",color:"#8A949C"},recRow:{gap:9,paddingBottom:18},recipient:{width:78,height:84,borderRadius:14,backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E1E7EC",alignItems:"center",justifyContent:"center"},recName:{fontSize:9,fontFamily:"GoogleSansFlex_400Regular",color:"#47535E",marginTop:6,textAlign:"center"},addRecipient:{width:78,height:84,borderRadius:14,backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E1E7EC",alignItems:"center",justifyContent:"center"},addCircle:{width:36,height:36,borderRadius:18,borderWidth:1,borderColor:"#D7DEE4",alignItems:"center",justifyContent:"center"},amountStep:{backgroundColor:"#EAF3F7",borderRadius:2,paddingTop:1,paddingBottom:20},amountStepHead:{flexDirection:"row",justifyContent:"space-between",alignItems:"center",marginBottom:10},amountStepLabel:{fontSize:13,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#1B2933"},amountStepCount:{fontSize:10,fontFamily:"GoogleSansFlex_400Regular",color:"#68757D"},amountProgressTrack:{height:4,borderRadius:2,backgroundColor:"#D4E0E5",overflow:"hidden",marginBottom:28},amountProgressFill:{height:4,width:"67%",backgroundColor:"#0798A7",borderRadius:2},recipientProfile:{alignItems:"center",marginBottom:25},recipientProfileImage:{width:58,height:58,borderRadius:29,borderWidth:2,borderColor:"#FFFFFF"},recipientProfileRing:{position:"absolute",top:-3,width:64,height:64,borderRadius:32,borderWidth:1,borderColor:"#A9C9D0"},recipientProfileName:{fontSize:20,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#17252D",marginTop:10},recipientProfileWallet:{fontSize:11,fontFamily:"GoogleSansFlex_400Regular",color:"#58666D",marginTop:3},profilePage:{padding:20,paddingBottom:105},profileCard:{backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E0E7ED",borderRadius:20,padding:18,flexDirection:"row",alignItems:"center",gap:12},profileName:{fontSize:14,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",color:"#26333E"},profileSub:{fontFamily:"GoogleSansFlex_400Regular",fontSize:10,color:"#7E8992",marginTop:4},profileSection:{fontSize:9,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",letterSpacing:1.2,color:"#8A959D",marginTop:25,marginBottom:8},profileMenu:{backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E0E7ED",borderRadius:17,paddingHorizontal:14},menu:{height:54,borderBottomWidth:1,borderBottomColor:"#EDF0F3",flexDirection:"row",alignItems:"center",gap:12},menuText:{flex:1,fontSize:12,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#35424D"},logout:{height:49,borderRadius:13,backgroundColor:"#FFF0EF",alignItems:"center",justifyContent:"center",marginTop:20},logoutText:{fontSize:12,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",color:"#B43D35"},receiptPage:{padding:20,paddingBottom:50},successCircle:{width:72,height:72,borderRadius:36,backgroundColor:"#3E765D",alignSelf:"center",alignItems:"center",justifyContent:"center",marginTop:35},receiptTitle:{textAlign:"center",fontSize:22,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",color:"#24313C",marginTop:15},receiptAmount:{textAlign:"center",fontSize:32,fontFamily:"GoogleSansFlex_900Black",fontWeight:"900",color:"#1E2C37",marginTop:6},receiptStatus:{textAlign:"center",fontSize:10,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",color:"#3E765D",marginTop:5},receiptCard:{backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E0E7ED",borderRadius:18,padding:16,marginTop:24},secondaryButton:{height:50,borderRadius:13,borderWidth:1,borderColor:"#D8E0E7",alignItems:"center",justifyContent:"center",marginTop:10},secondaryText:{fontSize:12,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",color:"#0B4CCB"},detailStatus:{height:45,borderRadius:13,backgroundColor:"#EAF3EE",flexDirection:"row",alignItems:"center",justifyContent:"center",gap:8,marginBottom:10},detailStatusText:{fontSize:11,fontFamily:"GoogleSansFlex_800ExtraBold",fontWeight:"800",color:"#3E765D"},overlay:{position:"absolute",top:0,left:0,right:0,bottom:0,backgroundColor:"#16233088",justifyContent:"flex-end",zIndex:50},sheet:{backgroundColor:"#FFFFFF",borderTopLeftRadius:24,borderTopRightRadius:24,padding:22,paddingBottom:35},sheetHead:{flexDirection:"row",justifyContent:"space-between",alignItems:"center",marginBottom:5},sheetTitle:{fontSize:20,fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700",color:"#1C2934"},sheetHint:{fontFamily:"GoogleSansFlex_400Regular",fontSize:10,color:"#89949D",marginBottom:18},bottom:{position:"absolute",left:12,right:12,bottom:10,height:70,borderRadius:25,backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#DCE3E9",flexDirection:"row",alignItems:"center",justifyContent:"space-around",paddingHorizontal:5,elevation:7,zIndex:20},nav:{width:54,alignItems:"center"},navText:{fontSize:8,fontFamily:"GoogleSansFlex_500Medium",fontWeight:"500",color:"#8B969F",marginTop:3},navActive:{color:"#0B63E8",fontFamily:"GoogleSansFlex_700Bold",fontWeight:"700"},fab:{width:55,height:55,borderRadius:28,backgroundColor:"#0B4CCB",alignItems:"center",justifyContent:"center",elevation:6},actionTextDummy:{fontFamily:"GoogleSansFlex_400Regular"}
});
