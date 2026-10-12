# Customer cash-out sandbox workflow

## Scope

This flow is **sandbox-only**. Agent redemption posts an internal ledger entry that records a simulated disbursement. It does not send money to a bank, mobile-money provider, or physical cash network. Do not use this as evidence of a real payout.

## Customer endpoints

- `POST /api/v1/withdrawals` — authenticated customer creates a request. Required `Idempotency-Key` header and JSON body `{"amount":25.00,"currencyCode":"USD","transactionPin":"1234"}`. Amount is limited to USD 1.00–1,000.00, maximum two decimal places.
- `GET /api/v1/withdrawals` — customer's own request history.
- `POST /api/v1/withdrawals/{reference}/cancel` — cancel an unredeemed request and refund reserved funds.

Requests expire after 30 minutes. Funds are reserved in the wallet and posted to the cash-out escrow ledger account. Cancellation or expiry posts the reverse ledger movement and credits the wallet balance. The scheduled expiry sweep runs every 60 seconds by default.

## Agent endpoints

- `GET /api/v1/agent/cashouts` — queue of pending, unexpired requests for an authenticated, active provisioned agent.
- `POST /api/v1/agent/cashouts/redeem` — authenticated agent confirms a sandbox redemption with `{"withdrawalReference":"WDR-...","transactionPin":"1234"}`.

An agent must have an identity account, a transaction PIN, and an active row in `epay_cashout.agents`. Provisioning is deliberately not exposed through a public API. An authorised operator must create and approve the agent record using the internal provisioning procedure:

1. Create the agent identity through the approved identity onboarding process.
2. Have the agent sign in and set a transaction PIN through the existing transaction-PIN endpoint.
3. Record the identity user's UUID in `epay_cashout.agents`, with a unique agent number, display name, and `ACTIVE` status.
4. Confirm the agent's identity and permissions out-of-band before activating the row.

The customer and agent both require valid JWT sessions. Agent redemption verifies the agent's PIN, locks the withdrawal row, checks its state and expiry, then posts escrow debit / sandbox disbursement-clearing credit. The row records the redeeming agent. A second redemption is rejected because only `PENDING_AGENT` requests can be completed.

## Production requirements not implemented

Before live deployment, replace the simulated disbursement clearing with a reconciled cash/settlement model; introduce agent float accounting and limits, formal agent KYC and approval, device binding, audit alerts, payout dispute/reversal controls, operational monitoring, and an independently verified physical or provider payout confirmation. Never mark a live payout completed merely because an agent tapped a button.
