"use client";

import {API_VERSION, Amount, formatMoney, sumAmounts} from "../lib/money";
import {useEffect, useState} from "react";

type AdminUser = {userNumber: string; userType: string; status: string; createdAt: string};
type UserPage = {items: AdminUser[]; page: number; size: number; total: number};
type AuditEvent = {eventId: string; actorType: string; action: string; resourceType: string; createdAt: string; correlationId?: string | null};
type AuditPage = {items: AuditEvent[]; page: number; size: number; total: number};
type AdminPayment = {paymentNumber: string; status: string; channel: string; paymentMethod: string; amount: Amount; feeAmount: Amount; taxAmount: Amount; totalAmount: Amount; currencyCode: string; reference?: string | null; createdAt: string; completedAt?: string | null};
type PaymentPage = {items: AdminPayment[]; page: number; size: number; total: number};

type Overview = {
  users: number;
  customers: number;
  wallets: number;
  payments: number;
  ledgerTransactions: number;
};

const metrics: {key: keyof Overview; label: string; description: string}[] = [
  {key: "users", label: "Identity accounts", description: "Registered platform identities"},
  {key: "customers", label: "Customers", description: "Customer profiles"},
  {key: "wallets", label: "Wallets", description: "Wallet records across the platform"},
  {key: "payments", label: "Payments", description: "Payment records"},
  {key: "ledgerTransactions", label: "Ledger transactions", description: "Financial transaction records"}
];

export default function AdminPage() {
  const [overview, setOverview] = useState<Overview | null>(null);
  const [users, setUsers] = useState<UserPage | null>(null);
  const [audit, setAudit] = useState<AuditPage | null>(null);
  const [payments, setPayments] = useState<PaymentPage | null>(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);

  async function loadOverview() {
    setLoading(true);
    setError("");
    try {
      const raw = localStorage.getItem("epay_auth");
      if (!raw) throw new Error("Sign in with an authorised administrator account to continue.");
      const auth = JSON.parse(raw) as {token?: string};
      if (!auth.token) throw new Error("Your session is missing. Sign in again.");
      const response = await fetch("/api/backend/api/v1/admin/overview", {
        headers: {Authorization: `Bearer ${auth.token}`, "E-Pay-Version": API_VERSION}
      });
      if (response.status === 401) throw new Error("Your session has expired. Sign in again.");
      if (response.status === 403) throw new Error("Access denied. This workspace requires an ADMIN role.");
      if (!response.ok) throw new Error(`Unable to load administrative overview (HTTP ${response.status}).`);
      const data = await response.json() as Overview;
      setOverview(data);
      const userResponse = await fetch("/api/backend/api/v1/admin/users?page=0&size=20", {
        headers: {Authorization: `Bearer ${auth.token}`, "E-Pay-Version": API_VERSION}
      });
      if (!userResponse.ok) throw new Error(`Unable to load user directory (HTTP ${userResponse.status}).`);
      setUsers(await userResponse.json() as UserPage);
      const auditResponse = await fetch("/api/backend/api/v1/admin/audit-events?page=0&size=25", {
        headers: {Authorization: `Bearer ${auth.token}`, "E-Pay-Version": API_VERSION}
      });
      if (!auditResponse.ok) throw new Error(`Unable to load audit events (HTTP ${auditResponse.status}).`);
      setAudit(await auditResponse.json() as AuditPage);
      const paymentResponse = await fetch("/api/backend/api/v1/admin/payments?page=0&size=25", {
        headers: {Authorization: `Bearer ${auth.token}`, "E-Pay-Version": API_VERSION}
      });
      if (!paymentResponse.ok) throw new Error(`Unable to load recent payments (HTTP ${paymentResponse.status}).`);
      setPayments(await paymentResponse.json() as PaymentPage);
    } catch (e) {
      setError(e instanceof Error ? e.message : "Unable to load the administrative overview.");
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => { void loadOverview(); }, []);

  return <main className="adminPage">
    <header className="adminHeader">
      <a href="/" className="adminBrand"><img src="/Epay-Logo.svg" alt="e-Pay" /> <span>ADMINISTRATION</span></a>
      <a className="adminBack" href="/">Customer app ↗</a>
    </header>
    <section className="adminIntro">
      <p className="adminEyebrow">OPERATIONS CONSOLE</p>
      <h1>Platform overview</h1>
      <p>Read-only operational totals from the e-Pay core database.</p>
    </section>
    {error && <section className="adminMessage" role="alert"><strong>Unable to open overview</strong><p>{error}</p><button onClick={() => void loadOverview()}>Try again</button></section>}
    {loading && <p className="adminLoading" role="status">Loading platform metrics…</p>}
    {!loading && overview && <section className="adminMetrics" aria-label="Platform metrics">
      {metrics.map(metric => <article className="adminMetric" key={metric.key}>
        <span>{metric.label}</span>
        <strong>{overview[metric.key].toLocaleString()}</strong>
        <p>{metric.description}</p>
      </article>)}
    </section>}
    {!loading && users && <section className="adminUsers">
      <div className="adminUsersHead"><div><h2>Recent identity accounts</h2><p>Read-only directory · newest accounts first</p></div><span>{users.total.toLocaleString()} total</span></div>
      <div className="adminTableWrap"><table><thead><tr><th>User number</th><th>Account type</th><th>Status</th><th>Created</th></tr></thead>
        <tbody>{users.items.map(user => <tr key={user.userNumber}><td>{user.userNumber}</td><td>{user.userType}</td><td><span className={user.status.toUpperCase() === "ACTIVE" ? "adminStatus active" : "adminStatus"}>{user.status}</span></td><td>{user.createdAt ? new Date(user.createdAt).toLocaleString() : "—"}</td></tr>)}
        {users.items.length === 0 && <tr><td colSpan={4}>No identity accounts found.</td></tr>}</tbody>
      </table></div>
    </section>}
    {!loading && audit && <section className="adminUsers">
      <div className="adminUsersHead"><div><h2>Recent audit events</h2><p>Read-only activity records from the audit store</p></div><span>{audit.total.toLocaleString()} total</span></div>
      <div className="adminTableWrap"><table><thead><tr><th>Time</th><th>Actor type</th><th>Action</th><th>Resource</th><th>Correlation</th></tr></thead>
        <tbody>{audit.items.map(event => <tr key={event.eventId}><td>{event.createdAt ? new Date(event.createdAt).toLocaleString() : "—"}</td><td>{event.actorType}</td><td>{event.action}</td><td>{event.resourceType}</td><td>{event.correlationId || "—"}</td></tr>)}
        {audit.items.length === 0 && <tr><td colSpan={5}>No audit events recorded.</td></tr>}</tbody>
      </table></div>
    </section>}
    {!loading && payments && <section className="adminUsers">
      <div className="adminUsersHead"><div><h2>Recent payments</h2><p>Read-only payment monitoring · newest first</p></div><span>{payments.total.toLocaleString()} total</span></div>
      <div className="adminTableWrap"><table><thead><tr><th>Created</th><th>Payment number</th><th>Status</th><th>Channel / method</th><th>Amount</th><th>Fees + tax</th><th>Total</th><th>Reference</th></tr></thead>
        <tbody>{payments.items.map(payment => <tr key={payment.paymentNumber}><td>{payment.createdAt ? new Date(payment.createdAt).toLocaleString() : "—"}</td><td>{payment.paymentNumber}</td><td><span className={payment.status.toUpperCase() === "COMPLETED" ? "adminStatus active" : "adminStatus"}>{payment.status}</span></td><td>{payment.channel} / {payment.paymentMethod}</td><td>{payment.currencyCode} {formatMoney(payment.amount, payment.currencyCode)}</td><td>{payment.currencyCode} {formatMoney(sumAmounts([payment.feeAmount, payment.taxAmount], payment.currencyCode), payment.currencyCode)}</td><td>{payment.currencyCode} {formatMoney(payment.totalAmount, payment.currencyCode)}</td><td>{payment.reference || "—"}</td></tr>)}
        {payments.items.length === 0 && <tr><td colSpan={8}>No payment records found.</td></tr>}</tbody>
      </table></div>
    </section>}
    <section className="adminNotice">
      <strong>Administrative controls are being implemented in stages.</strong>
      <p>This first view is read-only. User status changes, transaction intervention, refunds, settlement actions and audit exports must remain server-authorised and auditable before being enabled here.</p>
    </section>
    <footer className="adminFooter">e-Pay · Internal administration · All access is checked by the backend</footer>
    <style jsx>{`
      .adminPage{min-height:100vh;padding:28px clamp(18px,5vw,72px);background:radial-gradient(ellipse at 70% 0%,#dbe5f1,#f3f6f9 48%,#f8fafc);color:#203654}
      .adminHeader{max-width:1280px;margin:auto;display:flex;justify-content:space-between;align-items:center;padding:12px 0 28px;border-bottom:1px solid #dce4ed}
      .adminBrand{display:flex;align-items:center;gap:14px;text-decoration:none;color:#425c81;font-size:10px;letter-spacing:1.5px;font-weight:800}
      .adminBrand img{width:125px;height:40px;object-fit:contain}
      .adminBack{color:#405d87;text-decoration:none;font-size:13px;font-weight:700}
      .adminIntro,.adminMetrics,.adminNotice,.adminFooter{max-width:1280px;margin-left:auto;margin-right:auto}
      .adminIntro{padding:46px 0 24px}
      .adminEyebrow{font-size:10px;font-weight:800;letter-spacing:2px;color:#e38a11}
      h1{font-size:clamp(30px,4vw,44px);letter-spacing:-1.4px;margin:8px 0}
      .adminIntro>p:last-child{color:#74839a;font-size:14px}
      .adminMetrics{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:14px}
      .adminMetric{background:#ffffffc9;border:1px solid #fff;border-radius:18px;padding:24px;box-shadow:0 12px 30px #344b660a}
      .adminMetric span{font-size:12px;color:#77849a}
      .adminMetric strong{display:block;font-size:clamp(28px,3vw,38px);font-weight:600;letter-spacing:-1px;margin:20px 0 8px}
      .adminMetric p{font-size:12px;color:#8591a3;margin:0}
      .adminUsers{max-width:1280px;margin:18px auto 0;background:#ffffffc9;border:1px solid #fff;border-radius:18px;padding:20px;box-shadow:0 12px 30px #344b660a}
      .adminUsersHead{display:flex;justify-content:space-between;align-items:center;gap:12px;margin-bottom:14px}
      .adminUsersHead h2{font-size:17px;margin:0 0 5px}.adminUsersHead p{font-size:12px;color:#74839a;margin:0}.adminUsersHead>span{font-size:11px;color:#718199}
      .adminTableWrap{overflow-x:auto}table{width:100%;border-collapse:collapse;text-align:left;font-size:12px}th{font-size:10px;letter-spacing:.6px;text-transform:uppercase;color:#7d8aa0;background:#f3f6fa}th,td{padding:12px 10px;border-bottom:1px solid #e9eef4;white-space:nowrap}td{color:#354a68}tbody tr:last-child td{border-bottom:0}
      .adminStatus{display:inline-block;border-radius:20px;padding:4px 8px;background:#fce9e8;color:#a43b35;font-size:10px;font-weight:700}.adminStatus.active{background:#e8f5ee;color:#28764e}
      .adminNotice{margin-top:18px;border:1px solid #e4eaf1;background:#f8fafc;border-radius:14px;padding:18px 20px;font-size:13px}
      .adminNotice p{color:#74839a;line-height:1.6;margin-bottom:0}
      .adminMessage{max-width:1280px;margin:12px auto;padding:18px;border-radius:14px;background:#fff0ef;color:#8d302b}
      .adminMessage p{font-size:13px;line-height:1.5}
      .adminMessage button{border:0;border-radius:8px;background:#405d87;color:#fff;padding:10px 14px;cursor:pointer}
      .adminLoading{max-width:1280px;margin:0 auto;padding:22px 0;color:#718199}
      .adminFooter{padding:34px 0 12px;color:#8a96a7;font-size:11px}
      @media(max-width:760px){.adminMetrics{grid-template-columns:repeat(2,minmax(0,1fr))}.adminMetric{padding:18px}.adminHeader{align-items:flex-start}.adminBrand{gap:8px}.adminBrand img{width:95px}.adminBrand span{font-size:8px}}
      @media(max-width:480px){.adminMetrics{grid-template-columns:1fr}.adminIntro{padding-top:32px}}
    `}</style>
  </main>;
}
