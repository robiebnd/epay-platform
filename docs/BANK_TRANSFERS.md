# Wallet to bank transfers

Send money from an e-Pay wallet to a bank account over an external rail. The transfer follows the
v2 payment state machine, and **funds are never released while the outcome is unknown**.

```
CREATED ──► REQUIRES_ACTION ──► PROCESSING ──► SUCCEEDED
   │              │    │            │  │
   │              │    └► EXPIRED   │  └► FAILED
   │              └► CANCELLED      └► UNKNOWN ──► SUCCEEDED | FAILED
   └► PROCESSING / FAILED
```

| Status | Meaning | Funds |
| --- | --- | --- |
| `REQUIRES_ACTION` | Step-up needed (medium risk). Confirm with the code sent by SMS within 10 minutes. | Held |
| `PROCESSING` | Sent to the rail, or about to be | Held |
| `UNKNOWN` | The rail did not give a clear answer (timeout). e-Pay keeps asking the rail. | Held |
| `SUCCEEDED` | The bank confirmed. Journal posted. | Debited |
| `FAILED` | The bank rejected it, or it never arrived. `failureCode` says why. | Returned |
| `EXPIRED` / `CANCELLED` | Step-up not completed, or cancelled by the customer | Returned |

## API

All endpoints need a signed-in customer and `E-Pay-Version: 2026-11-01`.

```http
POST /api/v1/bank-transfers
Idempotency-Key: 6f1c0a3e-...

{
  "amount": "250.00",
  "currencyCode": "USD",
  "bankCode": "CBZ",
  "accountNumber": "1234567890",
  "accountName": "Tendai Moyo",
  "reference": "Rent November",
  "transactionPin": "1357"
}
```

The response is the transfer, with `status`, `fee`, `total`, a masked account number and, when
`status` is `REQUIRES_ACTION`, a `challengeId` and `actionExpiresAt`.

| Action | Request |
| --- | --- |
| Confirm step-up | `POST /api/v1/bank-transfers/{reference}/confirm` with `{"challengeId": "...", "code": "123456"}` |
| Cancel (before sending) | `POST /api/v1/bank-transfers/{reference}/cancel` |
| Get one, with status history | `GET /api/v1/bank-transfers/{reference}` |
| List recent (50) | `GET /api/v1/bank-transfers` |

Fees come from the `BANK_TRANSFER_USD` policy (sandbox: 1%, minimum 0.50, maximum 10.00).

## How it stays correct

1. **Hold.** One database transaction checks the PIN, risk and fee, then places a hold for the total.
   Available balance drops immediately, so the funds cannot be spent twice.
2. **Send.** The rail is called with no database transaction open. Rails are idempotent on the
   e-Pay transfer reference, so a retried send never pays twice.
3. **Apply.** The answer is recorded in a second transaction. `SUCCEEDED` captures the hold and
   posts one balanced journal (customer DR total; rail clearing CR amount; fee and tax CR). `FAILED`
   releases the hold. `PENDING` or `UNKNOWN` keep it.
4. **Resolve.** A background job queries open transfers with backoff (30 s up to 1 h). A transfer
   still `UNKNOWN` after 15 minutes is flagged `needs_reconciliation` and logged for operations. It
   is never failed by guessing.
5. **Crash safety.** If the service stops between any two steps, the resolver finishes the job:
   a transfer that was never sent is sent, and one that was sent is queried.

Every state change is stored in `outbound_transfer_events` and returned as `history`.

## Sandbox scenarios

In local, test, CI and sandbox environments the `SANDBOX_BANK` rail is used. The **cents** of the
amount choose the outcome:

| Amount ends in | Result |
| --- | --- |
| `.01` | `FAILED` with `ACCOUNT_CLOSED` |
| `.02` | `UNKNOWN`, then `SUCCEEDED` about 60 seconds later |
| `.03` | `UNKNOWN` for 20 minutes (flagged for reconciliation), then `FAILED` |
| `.04` | `PROCESSING` (pending at the bank), then `SUCCEEDED` |
| anything else | `SUCCEEDED` |

Production deployments never register the sandbox rail. Until a live rail adapter is configured,
bank transfers return `RAIL_NOT_AVAILABLE` there.
