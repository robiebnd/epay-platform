# e-Pay Platform

Interoperable digital payments and financial infrastructure platform.

## Phase 1 — Sandbox Financial Core

Implemented:

- Identity and authentication
- Customer and sandbox KYC profile
- USD wallet
- Double-entry ledger
- Controlled sandbox funding
- Wallet-to-wallet transfers
- Immutable payment history/statements
- Partial and full payment refunds
- Idempotency and concurrency protection
- Audit trail
- Transactional outbox
- Ledger/wallet reconciliation
- PostgreSQL + Flyway
- Health endpoint

### Financial rules

1. The ledger is the source of truth for money.
2. Posted financial history is immutable.
3. Every posted journal must balance debits and credits.
4. Every money-moving request must be idempotent.
5. Currency is explicit on every monetary amount.
6. Wallet balances are projections, not the accounting authority.
7. Refunds create new reverse postings; original payments are never edited.
8. Provider uncertainty will be handled as an unresolved state when external rails are introduced.

No production money movement is enabled by Phase 1.

## Roadmap foundation status

The backend has now progressed beyond the initial wallet sandbox:

- **Phase 3 — Payment engine and fees:** fee policies, fee quotes, tax fields, payment state transitions, multi-line balanced ledger postings.
- **Phase 4 — P2P:** wallet transfer flow remains the primary controlled internal payment path, with idempotency, PIN enforcement, balance concurrency controls and risk screening.
- **Phase 5 — Merchant and QR:** merchant accounts and QR code domain/API foundations.
- **Phase 6 — Gateway:** checkout sessions, payment links, payment-rail abstraction and signed webhook primitives.
- **Phase 7 — Payouts and invoices:** payout and invoice domain/API foundations.
- **Phase 8 — Fraud and AML:** risk cases, transaction thresholds and AML alert foundations.
- **Phase 9 — Settlement and reconciliation:** settlement batches and exception structures.
- **Phase 10 — Admin and reporting:** administrative action and report-run structures.
- **Phase 11 — External rails:** provider registry and provider-transaction tracking structures.
- **Phase 12 — Scale and internationalization:** ZWG currency, FX-rate and regional structures.

These are **engineering foundations, not a claim of production readiness**. Provider credentials, live rails, RBZ/EMVCo certification, production AML/KYC workflows, operational controls, load/DR testing and full end-to-end acceptance remain required before real-money activation.

## Local sandbox

Requirements:

- Java 21
- Maven
- Docker Desktop

Start infrastructure:

```powershell
cd infrastructure/docker
docker compose up -d
```

Start the API:

```powershell
mvn -pl services/epay-core spring-boot:run
```

API base URL:

```
http://localhost:8090
```

Health check:

```
GET http://localhost:8090/actuator/health
```

## Sandbox test flow

### 1. Register customer A

```http
POST /api/v1/auth/register
Content-Type: application/json

{
  "firstName": "Alice",
  "middleName": "",
  "lastName": "Tester",
  "password": "TestPassword123!",
  "nationality": "ZW",
  "countryOfResidence": "ZW"
}
```

Save the returned `userNumber` and `walletNumber`.

### 2. Register customer B

Repeat registration with a different customer and save the second wallet number.

### 3. Login and device verification

New devices require OTP verification before a server session is issued. Login returns a short-lived access token plus a rotating refresh token.

```http
POST /api/v1/auth/login
Content-Type: application/json

{
  "userNumber": "<USER_NUMBER>",
  "password": "TestPassword123!"
}
```

Use the returned JWT as:

```
Authorization: Bearer <TOKEN>
```

### 4. Fund customer A

```http
POST /api/v1/sandbox/funding
Authorization: Bearer <TOKEN>
Idempotency-Key: fund-a-001
Content-Type: application/json

{
  "amount": 100,
  "currencyCode": "USD",
  "reference": "sandbox-test"
}
```

### 5. Set the transaction PIN

The transaction PIN is required for every wallet transfer.

```http
POST /api/v1/security/transaction-pin
Authorization: Bearer <TOKEN>
Content-Type: application/json

{"pin":"1234"}
```

### 6. Transfer to customer B

```http
POST /api/v1/transfers
Authorization: Bearer <TOKEN_A>
Idempotency-Key: transfer-001
Content-Type: application/json

{
  "recipientWalletNumber": "<WALLET_B>",
  "amount": 40,
  "currencyCode": "USD",
  "reference": "test-transfer"
}
```

Save the returned `paymentNumber`.

### 7. Refund

```http
POST /api/v1/payments/<PAYMENT_NUMBER>/refunds
Authorization: Bearer <TOKEN_A>
Idempotency-Key: refund-001
Content-Type: application/json

{
  "amount": 15,
  "currencyCode": "USD",
  "reason": "sandbox refund"
}
```

Expected remaining refundable amount: `25.00`.

### 8. Replay idempotent requests

Repeat the same funding, transfer and refund requests with the same idempotency keys. They must not create duplicate financial transactions.

### 9. Verify statements

Use the wallet statement endpoint implemented in Phase 1 to verify:

- funding
- outgoing transfer
- incoming transfer
- refund reversal

### 10. Run reconciliation

Use the admin reconciliation endpoint and expect:

```json
{
  "balanced": true,
  "issues": []
}
```

## Important

This environment is a financial sandbox. Do not connect real payment rails, bank credentials, mobile-money credentials, card acquiring credentials, or production provider accounts until the gateway, settlement, reconciliation, risk, KYC/AML, and operational controls are completed and separately tested.


## Customer sandbox app

The Phase 1 customer application lives in `frontend/` and is intentionally connected only to the local sandbox API.

Start the API first:

```powershell
mvn -pl services/epay-core spring-boot:run
```

Then start the customer app:

```powershell
cd frontend
Copy-Item .env.example .env.local
npm install
npm run dev
```

Open:

```
http://localhost:3000
```

The customer journey is now testable from the browser:

1. Create a customer account.
2. Sign in.
3. View the USD wallet.
4. Add controlled sandbox funds.
5. Send money to another e-Pay wallet.
6. Refresh and inspect immutable transaction history.
7. Issue a partial/full refund against a completed payment.
8. Exercise error states such as insufficient funds, invalid wallet numbers and over-refunds.
9. Log out and sign back in to verify session persistence.

The frontend sends an idempotency key for every money-moving action. No production payment rail is connected.


## Native mobile app

The intended customer product is the native mobile application under `mobile/`. The web client remains a development/sandbox client; the mobile app is the product direction for the EcoCash-style wallet experience.

Requirements:

- Node.js 20+
- Expo tooling
- Android Studio / Android emulator, or a physical Android device
- The Phase 1 API running on port 8090

Start the API:

```powershell
mvn -pl services/epay-core spring-boot:run
```

For Android Emulator:

```powershell
cd mobile
Copy-Item .env.example .env.local
npm install
npm start
```

The default Android API URL is `http://10.0.2.2:8090`. For a physical device, replace `EXPO_PUBLIC_API_BASE_URL` with the computer's LAN address.

Current native customer flow:

- Registration
- Login/session persistence
- Wallet home
- Available balance
- Send money
- Sandbox funding
- Receive wallet number
- Activity/history
- Account area
- Logout
- Mobile error/loading states

Implemented security foundations now include transaction PIN enforcement, new-device OTP verification, server-side sessions, short-lived access JWTs, rotating refresh tokens, session revocation, and login/PIN lockout controls. Biometric unlock, QR payments, bill payment, airtime, cash-in/out, merchant payments, and agent services remain intentionally unrepresented until their corresponding backend/security domains exist.

<!-- build hardening -->


Payment foundation: beneficiaries and payment detail APIs are now being added to support the native customer flow.
