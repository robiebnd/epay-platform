"use client";

import {FormEvent, useEffect, useMemo, useState} from "react";
import {API_VERSION, Amount, formatMoney, parseUserAmount, sumAmounts} from "./lib/money";

// Keep browser requests same-origin; Next.js proxies them to Spring Boot.
// Backend host is configured server-side with EPAY_BACKEND_URL in next.config.mjs.
const API = "/api/backend";
type Screen = "login"|"register"|"verify"|"dashboard";
type Wallet = {walletNumber:string;currencyCode:string;ledgerBalance:Amount;availableBalance:Amount;status:string};
type StatementEntry = {transactionNumber:string;transactionType:string;status:string;direction:string;amount:Amount;currencyCode:string;reference:string;description:string;createdAt:string};
type Statement = {currencyCode:string;ledgerBalance:Amount;availableBalance:Amount;entries:StatementEntry[];hasNext:boolean};
type Auth = {token:string;userNumber:string;displayName?:string};
type CustomerProfile = {firstName?:string|null;lastName?:string|null;customerNumber?:string|null};

function normalizePhoneNumber(value:string){
  const input=value.trim().replace(/[\s().-]/g,"");
  if(/^0[0-9]{9}$/.test(input)) return `+263${input.slice(1)}`;
  if(/^263[0-9]{9}$/.test(input)) return `+${input}`;
  return input;
}
function isValidE164(value:string){return /^\+[1-9]\d{7,14}$/.test(value);}

async function api(path:string, init:RequestInit={}, token?:string){
  const headers = new Headers(init.headers);
  headers.set("Content-Type","application/json");
  // Opt in to the dated API version: amounts arrive as exact decimal strings.
  headers.set("E-Pay-Version",API_VERSION);
  if(token) headers.set("Authorization",`Bearer ${token}`);
  let res:Response;
  try {
    res=await fetch(`${API}${path}`,{...init,headers});
  } catch {
    throw new Error("Cannot reach the e-Pay API. Check that the backend is running on port 8090 and restart the web app.");
  }
  const raw=await res.text();
  let body:any={};
  try { body=raw?JSON.parse(raw):{} } catch { body={message:raw}; }
  if(!res.ok){
    const detail = body.code || body.error || body.message || body.detail || (typeof raw === "string" && raw.trim() && !raw.trimStart().startsWith("<") ? raw.trim() : "");
    const message = detail || `The API returned HTTP ${res.status} for ${path}. Check that the latest Spring Boot backend is running on port 8090 and that its registration endpoint is public.`;
    throw new Error(message);
  }
  return body;
}
function money(n:Amount|number|null|undefined,c="USD"){return formatMoney(n??"0",c)}
function idempotency(){return crypto.randomUUID()}
function requireAmount(input:string){const a=parseUserAmount(input,"USD");if(!a)throw new Error("Enter a valid amount with at most 2 decimal places.");return a}
function getDeviceIdentifier(){
  const key="epay_device_identifier";
  let identifier=localStorage.getItem(key);
  if(!identifier){identifier=`web-${crypto.randomUUID()}`;localStorage.setItem(key,identifier);}
  return identifier;
}

export default function Home(){
  const [screen,setScreen]=useState<Screen>("login");
  const [auth,setAuth]=useState<Auth|null>(null);
  const [wallet,setWallet]=useState<Wallet|null>(null);
  const [customerProfile,setCustomerProfile]=useState<CustomerProfile|null>(null);
  const customerName=[customerProfile?.firstName?.trim(),customerProfile?.lastName?.trim()].filter(Boolean).join(" ");
  const [statement,setStatement]=useState<Statement|null>(null);
  const [loading,setLoading]=useState(false);
  const [notice,setNotice]=useState<{type:"success"|"error";text:string}|null>(null);
  const [login,setLogin]=useState({userNumber:"",password:""});
  const [registeredName,setRegisteredName]=useState("");
  const [pendingVerification,setPendingVerification]=useState<{userNumber:string;challengeId:string;deviceIdentifier:string;platform:string;appVersion:string}|null>(null);
  const [otpCode,setOtpCode]=useState("");
  const [register,setRegister]=useState({firstName:"",lastName:"",phoneNumber:"",password:"",nationality:"Zimbabwean",countryOfResidence:"Zimbabwe"});
  const [fund,setFund]=useState("100");
  const [transfer,setTransfer]=useState({recipientWalletNumber:"",amount:"",reference:""});
  const [refund,setRefund]=useState({paymentNumber:"",amount:"",reason:"Customer requested refund"});
  const [showFund,setShowFund]=useState(false);
  const [showSend,setShowSend]=useState(false);
  const [showRefund,setShowRefund]=useState(false);

  useEffect(()=>{
    const raw=localStorage.getItem("epay_auth");
    if(raw){try{const saved=JSON.parse(raw) as Auth;const displayName=saved.displayName||localStorage.getItem("epay_display_name")||undefined;const hydrated={...saved,displayName};setAuth(hydrated);setRegisteredName(displayName||"");setScreen("dashboard");}catch{}}
  },[]);
  useEffect(()=>{if(auth) refresh(auth.token)},[auth]);

  async function refresh(token=auth?.token){
    if(!token)return;
    try{
      setLoading(true);
      const [w,s,customer]=await Promise.all([
        api("/api/v1/wallets/me",{method:"GET"},token),
        api("/api/v1/wallets/me/statement",{method:"GET"},token),
        api("/api/v1/customers/me",{method:"GET"},token)
      ]);
      setWallet(w);setStatement(s);setCustomerProfile(customer as CustomerProfile);
    }catch(e:any){setNotice({type:"error",text:e.message});}
    finally{setLoading(false)}
  }
  function saveAuth(a:Auth){const displayName=a.displayName||registeredName||localStorage.getItem("epay_display_name")||undefined;const saved={...a,displayName};localStorage.setItem("epay_auth",JSON.stringify(saved));setAuth(saved);setScreen("dashboard");}
  function logout(){localStorage.removeItem("epay_auth");localStorage.removeItem("epay_display_name");setAuth(null);setWallet(null);setStatement(null);setCustomerProfile(null);setScreen("login");setNotice(null)}
  async function submitLogin(e:FormEvent){
    e.preventDefault();setLoading(true);setNotice(null);
    try{
      const deviceIdentifier=getDeviceIdentifier();
      const r=await api("/api/v1/auth/login",{method:"POST",body:JSON.stringify({...login,deviceIdentifier,platform:"WEB",appVersion:"1.0.0"})});
      if(r.otpRequired && r.challengeId){
        setPendingVerification({userNumber:r.userNumber||login.userNumber,challengeId:r.challengeId,deviceIdentifier,platform:"WEB",appVersion:"1.0.0"});
        setOtpCode("");
        setNotice({type:"success",text:"We need to verify this browser before signing you in. Enter the development OTP configured for your local backend."});
        setScreen("verify");
        return;
      }
      if(!r.token){
        setNotice({type:"error",text:"Sign-in did not return an access token. Please try again and check the backend response."});
        return;
      }
      saveAuth({token:r.token,userNumber:r.userNumber,displayName:registeredName||localStorage.getItem("epay_display_name")||undefined});
      setNotice({type:"success",text:"Welcome back."});
    }
    catch(e:any){setNotice({type:"error",text:e.message})}finally{setLoading(false)}
  }
  async function submitDeviceVerification(e:FormEvent){
    e.preventDefault();
    if(!pendingVerification){setScreen("login");setNotice({type:"error",text:"Your verification challenge is missing. Please sign in again."});return;}
    if(!/^\d{6}$/.test(otpCode.trim())){setNotice({type:"error",text:"Enter the six-digit verification code."});return;}
    setLoading(true);setNotice(null);
    try{
      const r=await api("/api/v1/auth/device/verify",{method:"POST",body:JSON.stringify({
        userNumber:pendingVerification.userNumber,
        challengeId:pendingVerification.challengeId,
        code:otpCode.trim(),
        deviceIdentifier:pendingVerification.deviceIdentifier,
        platform:pendingVerification.platform,
        appVersion:pendingVerification.appVersion
      })});
      if(!r.token){throw new Error("Device verification succeeded without returning an access token. Please sign in again.");}
      setPendingVerification(null);setOtpCode("");
      saveAuth({token:r.token,userNumber:r.userNumber||login.userNumber,displayName:registeredName||localStorage.getItem("epay_display_name")||undefined});
      setNotice(null);
    }catch(e:any){
      setNotice({type:"error",text:e.message||"Device verification failed. If the code expired, return to sign in and request a new one."});
    }finally{setLoading(false);}
  }
  async function submitRegister(e:FormEvent){
    e.preventDefault();setNotice(null);
    const phoneNumber=normalizePhoneNumber(register.phoneNumber);
    if(!isValidE164(phoneNumber)){
      setNotice({type:"error",text:"Enter a valid phone number with country code, e.g. +263771234567."});
      return;
    }
    setLoading(true);
    try{
      const r=await api("/api/v1/auth/register",{method:"POST",body:JSON.stringify({...register,phoneNumber})});
      const fullName=[register.firstName.trim(),register.lastName.trim()].filter(Boolean).join(" ");
      setRegisteredName(fullName);localStorage.setItem("epay_display_name",fullName);
      setLogin({userNumber:r.userNumber,password:register.password});
      setNotice({type:"success",text:`Account created. Your user number is ${r.userNumber}. Sign in to continue.`});
      setScreen("login");
    }catch(e:any){setNotice({type:"error",text:e.message})}finally{setLoading(false)}
  }
  async function fundWallet(e:FormEvent){
    e.preventDefault();if(!auth)return;setLoading(true);setNotice(null);
    try{
      const r=await api("/api/v1/sandbox/funding",{method:"POST",headers:{"Idempotency-Key":idempotency()},body:JSON.stringify({amount:requireAmount(fund),currencyCode:"USD",reference:"Sandbox funding"})},auth.token);
      setShowFund(false);setFund("100");setNotice({type:"success",text:`Funded ${money(r.amount)}. Transaction ${r.transactionNumber} completed.`});await refresh();
    }catch(e:any){setNotice({type:"error",text:e.message})}finally{setLoading(false)}
  }
  async function sendMoney(e:FormEvent){
    e.preventDefault();if(!auth)return;setLoading(true);setNotice(null);
    try{
      const r=await api("/api/v1/transfers",{method:"POST",headers:{"Idempotency-Key":idempotency()},body:JSON.stringify({recipientWalletNumber:transfer.recipientWalletNumber,amount:requireAmount(transfer.amount),currencyCode:"USD",reference:transfer.reference||"Wallet transfer"})},auth.token);
      setShowSend(false);setTransfer({recipientWalletNumber:"",amount:"",reference:""});setNotice({type:"success",text:`Sent ${money(r.amount)} successfully. Payment ${r.paymentNumber}.`});await refresh();
    }catch(e:any){setNotice({type:"error",text:e.message})}finally{setLoading(false)}
  }
  async function makeRefund(e:FormEvent){
    e.preventDefault();if(!auth)return;setLoading(true);setNotice(null);
    try{
      const r=await api(`/api/v1/payments/${encodeURIComponent(refund.paymentNumber)}/refunds`,{method:"POST",headers:{"Idempotency-Key":idempotency()},body:JSON.stringify({amount:requireAmount(refund.amount),currencyCode:"USD",reason:refund.reason})},auth.token);
      setShowRefund(false);setRefund({paymentNumber:"",amount:"",reason:"Customer requested refund"});setNotice({type:"success",text:`Refund ${r.refundNumber} completed. Remaining refundable: ${money(r.remainingRefundableAmount)}.`});await refresh();
    }catch(e:any){setNotice({type:"error",text:e.message})}finally{setLoading(false)}
  }

  if(screen==="login") return <AuthShell title="Welcome to e-Pay" subtitle="Your digital wallet for the sandbox.">
    {notice&&<Notice {...notice}/>}
    <form onSubmit={submitLogin} className="form">
      <Field label="User number"><input value={login.userNumber} onChange={e=>setLogin({...login,userNumber:e.target.value})} placeholder="EPY-..." required/></Field>
      <Field label="Password"><input type="password" value={login.password} onChange={e=>setLogin({...login,password:e.target.value})} placeholder="Your password" required/></Field>
      <button className="primary full" disabled={loading}>{loading?"Signing in…":"Sign in"}</button>
    </form>
    <p className="switch">New to e-Pay? <button onClick={()=>{setNotice(null);setScreen("register")}}>Create an account</button></p>
  </AuthShell>;

  if(screen==="verify") return <AuthShell title="Verify this device" subtitle="Enter the six-digit code to finish signing in to e-Pay.">
    {notice&&<Notice {...notice}/>}
    <form onSubmit={submitDeviceVerification} className="form">
      <Field label="Verification code"><input type="text" inputMode="numeric" autoComplete="one-time-code" pattern="[0-9]{6}" maxLength={6} value={otpCode} onChange={e=>setOtpCode(e.target.value.replace(/\D/g,"").slice(0,6))} placeholder="123456" aria-describedby="otp-hint" required/></Field>
      <p className="hint" id="otp-hint">For local development, use the OTP configured in your backend environment. Challenges expire after five minutes. SMS delivery is not used in local development mode.</p>
      <button className="primary full" disabled={loading||otpCode.length!==6}>{loading?"Verifying…":"Verify and sign in"}</button>
    </form>
    <p className="switch">Challenge expired or need a new code? <button disabled={loading} onClick={()=>{setPendingVerification(null);setOtpCode("");setNotice(null);setScreen("login")}}>Back to sign in</button></p>
  </AuthShell>;

  if(screen==="register") return <AuthShell title="Create your e-Pay account" subtitle="Open a sandbox USD wallet in under a minute.">
    {notice&&<Notice {...notice}/>}
    <form onSubmit={submitRegister} className="form">
      <Field label="First name"><input value={register.firstName} onChange={e=>setRegister({...register,firstName:e.target.value})} autoComplete="given-name" required/></Field>
      <Field label="Last name"><input value={register.lastName} onChange={e=>setRegister({...register,lastName:e.target.value})} required/></Field>
      <Field label="Mobile number"><input type="tel" inputMode="tel" autoComplete="tel" value={register.phoneNumber} onChange={e=>setRegister({...register,phoneNumber:e.target.value})} placeholder="+263771234567" aria-describedby="phone-hint" required/></Field>
      <p className="hint" id="phone-hint">Use your country code. Zimbabwe numbers starting with 0 are converted automatically.</p>
      <Field label="Password"><input type="password" minLength={8} value={register.password} onChange={e=>setRegister({...register,password:e.target.value})} required/></Field>
      <div className="grid2"><Field label="Nationality"><input value={register.nationality} onChange={e=>setRegister({...register,nationality:e.target.value})} required/></Field><Field label="Country of residence"><input value={register.countryOfResidence} onChange={e=>setRegister({...register,countryOfResidence:e.target.value})} required/></Field></div>
      <button className="primary full" disabled={loading}>{loading?"Creating…":"Create account"}</button>
    </form>
    <p className="switch">Already registered? <button onClick={()=>{setNotice(null);setScreen("login")}}>Sign in</button></p>
  </AuthShell>;

  const entries=statement?.entries||[];
  return <main className="app paynoApp">
    <div className="paynoFrame">
      <header className="paynoTopbar"><div className="brand"><img className="brandLogo" src="/Epay-Logo.svg" alt="e-Pay"/><small>Sandbox</small></div><div className="paynoTopActions"><button className="roundAction" aria-label="Notifications">♧</button><span className="avatarCircle">{(auth?.displayName||auth?.userNumber||"E").slice(0,1).toUpperCase()}</span></div></header>
      {notice&&<div className="noticeWrap"><Notice {...notice}/></div>}
      <div className="paynoLayout">
        <aside className="paynoSidebar">
          <button className="navActive" aria-label="Home">⌂</button><button aria-label="Cards" onClick={()=>setNotice({type:"error",text:"Cards are not yet connected to this sandbox account."})}>▣</button><button aria-label="Transactions" onClick={()=>document.getElementById("recent-transactions")?.scrollIntoView({behavior:"smooth"})}>▤</button><button aria-label="Profile" onClick={()=>setNotice({type:"success",text:auth?.displayName||auth?.userNumber||"Customer profile"})}>♙</button><div className="navSpacer"/><button aria-label="Refresh data" onClick={()=>refresh()} disabled={loading}>⚙</button><button aria-label="Log out" onClick={logout}>⇥</button>
        </aside>
        <section className="paynoMain">
          <div className="paynoTopCards">
            <div className="balanceCard paynoBalance"><div className="cardTop"><span>◉ &nbsp; Available Balance</span><span className="pill">USD</span></div><div className="balance">{wallet?money(wallet.availableBalance):"—"}</div><div className="walletNo">{wallet?.walletNumber||"Loading wallet…"}</div><div className="balanceFooter"><span>Available funds</span><strong>{wallet?money(wallet.availableBalance):"—"}</strong></div><h3>Quick Actions</h3><div className="paynoQuickActions"><button onClick={()=>setShowSend(true)}><span>↗</span>Send</button><button onClick={()=>setShowFund(true)}><span>＋</span>Add Funds</button><button onClick={()=>setShowRefund(true)}><span>▤</span>Pay Bills</button><button onClick={()=>setShowSend(true)}><span>▦</span>QR</button></div></div>
            <div className="paynoStats"><div className="statCard"><span>Ledger Balance</span><strong>{wallet?money(wallet.ledgerBalance):"—"}</strong><p>Account balance</p></div><div className="statCard"><span>Monthly Expense</span><strong>{money(sumAmounts(entries.filter(x=>x.direction!=="CREDIT").map(x=>x.amount)))}</strong><p>Based on loaded activity</p></div><div className="panel activityPanel"><div className="panelHead"><div><h2>Earning Activity</h2><p>Recent account activity</p></div><span className="activityPeriod">This period⌄</span></div><div className="activityBars"></div><div className="activitySummary"><strong>{money(sumAmounts(entries.filter(x=>x.direction==="CREDIT").map(x=>x.amount)))}</strong><span>Credits received</span></div></div></div>
          </div>
          <div className="paynoLower">
            <div className="panel recentPanel" id="recent-transactions"><div className="panelHead"><div><h2>Recent transactions</h2><p>Wallet activity</p></div><button className="textButton" onClick={()=>refresh()}>View All ↗</button></div>
              {entries.length===0?<Empty/>:<div className="transactions">{entries.slice(0,7).map((x,i)=><div className="tx" key={x.transactionNumber+i}><div className={x.direction==="CREDIT"?"txIcon credit":"txIcon debit"}>{x.direction==="CREDIT"?"↓":"↑"}</div><div className="txMain"><strong>{label(x)}</strong><span>{x.reference||x.description||x.transactionNumber}</span></div><div className={x.direction==="CREDIT"?"amount creditText":"amount"}>{x.direction==="CREDIT"?"+":"−"}{money(x.amount,x.currencyCode)}</div></div>)}</div>}
            </div>
            <div className="panel upcomingPanel"><div className="panelHead"><div><h2>Upcoming payments</h2><p>Payment shortcuts</p></div></div><button className="upcomingRow" onClick={()=>setShowSend(true)}><span>↗</span><div><strong>Send money</strong><small>Transfer to another e-Pay wallet</small></div><b>›</b></button><button className="upcomingRow" onClick={()=>setShowFund(true)}><span>＋</span><div><strong>Add funds</strong><small>Top up your sandbox wallet</small></div><b>›</b></button><button className="upcomingRow" onClick={()=>setShowRefund(true)}><span>↩</span><div><strong>Refund payment</strong><small>Refund an eligible payment</small></div><b>›</b></button></div>
          </div>
        </section>
        <aside className="paynoRight">
          <div className="panel sendPanel"><div className="panelHead"><div><h2>Send Money</h2><p>{auth?.displayName||auth?.userNumber}</p></div></div><div className="recipientChip"><span className="avatarCircle">{(auth?.displayName||auth?.userNumber||"E").slice(0,1).toUpperCase()}</span><div><strong>{auth?.displayName||"e-Pay customer"}</strong><small>{auth?.userNumber}</small></div><button onClick={()=>setShowSend(true)}>Change</button></div><div className="amountPreview"><span>Enter Amount</span><strong>{transfer.amount?money(parseUserAmount(transfer.amount)??"0"):"$0.00"}</strong><small>USD ⌄</small></div><button className="primary full" onClick={()=>setShowSend(true)}>Continue</button><div className="paynoCardPreview"><span>e-Pay</span><strong>WALLET</strong><small>{wallet?.walletNumber||"Your e-Pay wallet"}</small></div></div>
          <div className="panel profilePanel"><div className="profileHeading"><span className="avatarCircle">{(customerName||auth?.userNumber||"E").slice(0,1).toUpperCase()}</span><div><strong>{customerName||"e-Pay customer"}</strong><small>{auth?.userNumber}</small></div></div><div className="profileActions"><button onClick={()=>refresh()} disabled={loading}>Refresh data</button><button onClick={logout}>Log out</button></div></div>
        </aside>
      </div>
      <footer>e-Pay sandbox · No real money is moved</footer>
    </div>
    {showFund&&<Modal title="Add sandbox funds" onClose={()=>setShowFund(false)}><form onSubmit={fundWallet} className="form"><Field label="Amount (USD)"><input type="number" min="0.01" max="10000" step="0.01" value={fund} onChange={e=>setFund(e.target.value)} required/></Field><p className="hint">Maximum $10,000 per sandbox request.</p><button className="primary full" disabled={loading}>{loading?"Processing…":"Fund wallet"}</button></form></Modal>}
    {showSend&&<Modal title="Send money" onClose={()=>setShowSend(false)}><form onSubmit={sendMoney} className="form"><Field label="Recipient wallet number"><input value={transfer.recipientWalletNumber} onChange={e=>setTransfer({...transfer,recipientWalletNumber:e.target.value})} placeholder="WAL-..." required/></Field><Field label="Amount (USD)"><input type="number" min="0.01" step="0.01" value={transfer.amount} onChange={e=>setTransfer({...transfer,amount:e.target.value})} required/></Field><Field label="Reference"><input value={transfer.reference} onChange={e=>setTransfer({...transfer,reference:e.target.value})} placeholder="e.g. Test transfer"/></Field><button className="primary full" disabled={loading}>{loading?"Sending…":"Send money"}</button></form></Modal>}
    {showRefund&&<Modal title="Refund a payment" onClose={()=>setShowRefund(false)}><form onSubmit={makeRefund} className="form"><Field label="Payment number"><input value={refund.paymentNumber} onChange={e=>setRefund({...refund,paymentNumber:e.target.value})} placeholder="PAY-..." required/></Field><Field label="Amount (USD)"><input type="number" min="0.01" step="0.01" value={refund.amount} onChange={e=>setRefund({...refund,amount:e.target.value})} required/></Field><Field label="Reason"><input value={refund.reason} onChange={e=>setRefund({...refund,reason:e.target.value})}/></Field><button className="primary full" disabled={loading}>{loading?"Processing…":"Issue refund"}</button></form></Modal>}
  </main>
}
function label(x:StatementEntry){return x.transactionType==="WALLET_TRANSFER"?"Wallet transfer":x.transactionType==="SANDBOX_FUNDING"?"Sandbox funding":x.transactionType?.replaceAll("_"," ")||"Transaction"}
function AuthShell({title,subtitle,children}:{title:string;subtitle:string;children:React.ReactNode}){return <main className="auth"><div className="authCard"><div className="brand authBrand"><img className="brandLogo" src="/Epay-Logo.svg" alt="e-Pay" /><small>Sandbox</small></div><h1>{title}</h1><p className="muted">{subtitle}</p>{children}<div className="sandboxNote">Sandbox environment · No real money movement</div></div></main>}
function Field({label,children}:{label:string;children:React.ReactNode}){return <label className="field"><span>{label}</span>{children}</label>}
function Notice({type,text}:{type:"success"|"error";text:string}){return <div className={type==="success"?"notice success":"notice error"}>{text}</div>}
function Empty(){return <div className="empty"><div>◎</div><strong>No transactions yet</strong><span>Fund your wallet or send a payment to see activity here.</span></div>}
function Modal({title,onClose,children}:{title:string;onClose:()=>void;children:React.ReactNode}){return <div className="overlay" onMouseDown={e=>e.currentTarget===e.target&&onClose()}><div className="modal"><div className="modalHead"><h2>{title}</h2><button onClick={onClose}>×</button></div>{children}</div></div>}
