"use client";

import {useEffect, useState} from "react";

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
        headers: {Authorization: `Bearer ${auth.token}`}
      });
      if (response.status === 401) throw new Error("Your session has expired. Sign in again.");
      if (response.status === 403) throw new Error("Access denied. This workspace requires an ADMIN role.");
      if (!response.ok) throw new Error(`Unable to load administrative overview (HTTP ${response.status}).`);
      setOverview(await response.json() as Overview);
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
