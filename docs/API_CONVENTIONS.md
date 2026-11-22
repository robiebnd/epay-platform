# API conventions

These rules apply to every `/api/v1` endpoint.

## Versions

Send the version you built against in a dated header:

```
E-Pay-Version: 2026-11-01
```

Breaking changes only apply to clients that opt in to a version on or after the change, so an
integration keeps working until you upgrade it. Every response returns `E-Pay-Version` (the version
used, or `legacy`) and `E-Pay-Latest-Version`. A malformed version header returns `400
INVALID_API_VERSION`.

| Version | Change |
| --- | --- |
| `2026-11-01` | Monetary amounts in responses are decimal strings (`"125.50"`) instead of JSON numbers |
| *(none sent)* | Legacy: amounts are plain JSON numbers (never scientific notation) |

## Money

- Every amount has an ISO 4217 currency code.
- Send amounts as strings (`"125.50"`); numbers are also accepted and parsed exactly.
- Amounts may not have more decimal places than the currency allows (USD and ZWG: 2). `10.001 USD`
  is rejected with `AMOUNT_PRECISION_EXCEEDED`. Trailing zeros (`10.500`) are fine.
- Fees and tax are calculated at full precision and rounded once, to the currency's minor unit,
  with banker's rounding (HALF_EVEN).

## Idempotency

Every request that moves money takes an `Idempotency-Key` header (a UUID is ideal). Retrying with
the same key returns the original result and never moves money twice. Reusing a key with different
parameters returns `400 IDEMPOTENCY_KEY_REUSED`. A missing key returns `400
IDEMPOTENCY_KEY_REQUIRED`.

## Errors

Errors are [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) problem documents with
`Content-Type: application/problem+json`:

```json
{
  "type": "https://docs.epay.co.zw/errors/insufficient_funds",
  "title": "Insufficient funds",
  "status": 409,
  "code": "INSUFFICIENT_FUNDS",
  "instance": "/api/v1/transfers",
  "request_id": "req_8c1f2a...",
  "error": "INSUFFICIENT_FUNDS",
  "timestamp": "2026-11-22T06:21:44.120Z"
}
```

- Branch on `code`. Codes are stable and never renamed. `error` is a legacy alias for `code`.
- `status`: `400` invalid request · `401` not signed in · `403` not allowed · `404` not found ·
  `409` conflict or business rule (insufficient funds, already paid, concurrent update) · `500`
  internal error.
- Internal details are never returned. Quote `request_id` to support; it finds the exact request in
  the logs.

## Request IDs

Every response has a `Request-Id` header. It is also in error bodies and in server logs.
