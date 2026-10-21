# e-Pay Mobile Acceptance Test Plan

Scope: mobile customer and sandbox cash-out flows in the e-Pay Expo application. This checklist separates repository/CI evidence from tests that require a running API and an Android device. A successful build is not evidence that a live user journey has passed.

## Automated / repository evidence

| ID | Scenario | Evidence in repository | Current status |
|---|---|---|---|
| A-01 | Mobile TypeScript validation | `npm run typecheck` in mobile CI | **Passed** — commit `c5df9d5`; [run](https://github.com/robiebnd/epay-platform/actions/runs/39475627885) |
| A-02 | Android bundle export | `npx expo export --platform android` in Build workflow | **Passed** — commit `c5df9d5`; [run](https://github.com/robiebnd/epay-platform/actions/runs/39475627615) |
| A-03 | Backend verification | `mvn -B clean verify` in Build workflow, PostgreSQL 16 service | **Passed** — commit `c5df9d5`; [run](https://github.com/robiebnd/epay-platform/actions/runs/39475627615) |
| A-04 | Transfer ledger invariants and service behavior | `TransferServiceTest`, `LedgerPostingServiceTest`, `LedgerInvariantServiceTest` | Covered by CI; verify latest run |
| A-05 | Password-protected voucher claim, replay and PIN controls | `QrVoucherServiceTest` | Covered by CI; verify latest run |
| A-06 | Cash-out idempotency, agent authorization, invalid PIN, expiry/refund and one-time redemption | `WithdrawalServiceTest` | Covered by CI; verify latest run |
| A-07 | Registration mobile-number normalization and validation | Mobile registration logic review | Corrected in current source; requires device/API confirmation |
| A-08 | Access-token expiry and refresh-token rejection | Mobile auth request logic review | Corrected in current source; requires API session test |

## Manual end-to-end acceptance

Run against a dedicated non-production environment with test accounts and sandbox funding only. Do not use real customer funds.

| ID | Test | Pass criteria | Status |
|---|---|---|---|
| M-01 | Register with Zimbabwe number entered as `0771234567`, `+263771234567`, and with spaces | Accepted formats normalize to a single international format; invalid lengths and non-numeric values are rejected before submission | Not run on device |
| M-02 | Register with missing name, phone, or short password | Submission disabled; API does not create a partial account | Not run on device |
| M-03 | Sign in with valid and invalid credentials | Valid account signs in; invalid credentials show an actionable error without a crash | Not run on device |
| M-04 | Sign in from a new device | OTP challenge appears; wrong/expired code is rejected; correct code trusts device and opens the wallet | Not run on device |
| M-05 | Expired access token with valid refresh token | Request refreshes once, retries the original request once, and keeps the session | Not run against API |
| M-06 | Rejected/expired refresh token | Local credentials and private wallet data are cleared; user returns to sign-in | Not run against API |
| M-07 | Forbidden request (HTTP 403) | No refresh-token rotation and no automatic replay of the forbidden action | Logic corrected; runtime test pending |
| M-08 | Wallet, statement, and balance refresh | Balance and ledger/available balance match backend; failed refresh does not falsely clear the displayed balance or report success | Not run against API |
| M-09 | Transfer with valid PIN, invalid PIN, insufficient balance, and fee quote | Correct fee/total and status are shown; invalid or unaffordable transfer posts no ledger movement | Not run against API |
| M-10 | Retry transfer after timeout or lost response | Same logical operation uses the same idempotency key until wallet refresh confirms success; no duplicate debit/credit | Not run against API |
| M-11 | Create protected QR voucher; claim with wrong and correct password | Wrong password does not transfer value; correct password claims once; repeated claim cannot pay twice | Not run against API |
| M-12 | Cancel or expire voucher/withdrawal | Only eligible pending item can be cancelled; expired value is refunded once; final status is visible in history | Not run against API |
| M-13 | Cash-out agent queue and redemption | Customer cannot access agent queue; inactive agent/invalid PIN/duplicate redemption is rejected; sandbox ledger entry is balanced | Not run against API |
| M-14 | Network loss during a money operation | Clear pending/error state; retry is safe; app does not show a success receipt without server confirmation | Not run on device |
| M-15 | Android navigation, keyboard, scrolling, QR camera permission, and app resume | No clipped controls, inaccessible submit buttons, navigation traps, or permission crashes on a physical device | Not run on physical device |

## Production deployment gate

- Activate the explicit Spring profile with `SPRING_PROFILES_ACTIVE=prod`; do not deploy with development defaults.
- Set `EPAY_DB_URL`, `EPAY_DB_USERNAME`, `EPAY_DB_PASSWORD`, `EPAY_JWT_SECRET`, and `EPAY_OTP_DELIVERY_MODE` in the deployment secret manager/environment. Use a unique, high-entropy JWT secret and a verified OTP delivery provider.
- Confirm startup fails when required production configuration is missing; verify no fixed development OTP or sample JWT secret is used.
- Run migrations and reconciliation against a production-like database backup before release; confirm backup restore and rollback procedures.
- Confirm external cash disbursement, settlement providers, compliance and operational controls are explicitly approved before enabling real-money flows.

## Known scope boundaries

- Cash-out is a sandbox ledger simulation. It does not disburse physical cash.
- Airtime, data bundles, and bill payment remain previews until real providers and settlement callbacks are integrated.
- Google/Apple sign-in and account recovery are not connected.
- CI bundle export does not substitute for installation and physical-device testing.

## Acceptance rule

Phase 1 is **not accepted** until all critical money/security tests M-03 through M-14 pass against a running non-production API, and M-15 passes on a physical Android device. Record the environment/build, test account identifiers (never passwords or PINs), result, and any issue for each run.
