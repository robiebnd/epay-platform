# Merchant webhooks

e-Pay notifies your server when something happens to your money: a checkout is paid, or a refund
completes. Events are delivered at least once, signed, and retried for about two days.

## 1. Register an endpoint

Only the merchant's owner can manage endpoints. URLs must be `https://` on port 443 with a public
host name.

```http
POST /api/v1/merchants/{merchantNumber}/webhook-endpoints
Authorization: Bearer <token>
Content-Type: application/json

{"url": "https://shop.example.com/epay/webhooks"}
```

```json
{
  "endpoint": {
    "endpointReference": "we_4f1c...",
    "url": "https://shop.example.com/epay/webhooks",
    "status": "ACTIVE",
    "secretHint": "whsec_…Q2xm"
  },
  "signingSecret": "whsec_7d3J...Q2xm"
}
```

**`signingSecret` is shown once.** Store it in your secret manager. e-Pay keeps it encrypted
(AES-256-GCM) and never returns it again. To rotate, register a new endpoint, deploy the new secret,
then disable the old endpoint. Each merchant can have up to five active endpoints.

| Action | Request |
| --- | --- |
| List endpoints | `GET /api/v1/merchants/{merchantNumber}/webhook-endpoints` |
| Disable an endpoint | `DELETE /api/v1/merchants/{merchantNumber}/webhook-endpoints/{endpointReference}` |
| Recent deliveries (last 50) | `GET .../webhook-endpoints/{endpointReference}/deliveries` |
| Resend a delivery | `POST .../webhook-endpoints/{endpointReference}/deliveries/{deliveryId}/replay` |

## 2. Event format

```json
{
  "id": "evt_9a8b7c...",
  "object": "event",
  "type": "payment.succeeded",
  "api_version": "2026-11-01",
  "created": "2026-11-22T06:20:11.482Z",
  "data": {
    "object": {
      "object": "payment",
      "payment_number": "PAY-3F9A1C...",
      "status": "COMPLETED",
      "amount": "100.00",
      "fee": "2.00",
      "tax": "0.00",
      "total": "102.00",
      "currency": "USD",
      "reference": "CHK-7E21...",
      "created_at": "2026-11-22T06:20:11.301Z",
      "completed_at": "2026-11-22T06:20:11.301Z"
    }
  }
}
```

| Type | When |
| --- | --- |
| `payment.succeeded` | A customer paid one of your checkouts from their e-Pay wallet |
| `refund.succeeded` | A refund of one of your payments completed |

Amounts are always **decimal strings** with an ISO 4217 `currency`. Parse them with a decimal type,
never a float.

## 3. Verify the signature

Every request carries:

```
E-Pay-Signature: t=1795327213,v1=5f2b0c...e91a
```

`v1` is the hex HMAC-SHA256 of `"<t>.<raw request body>"` using your signing secret. Verify before
trusting anything in the body:

1. Read the **raw** body bytes (before any JSON parsing).
2. Compute `HMAC_SHA256(secret, t + "." + body)` and hex-encode it.
3. Compare with `v1` in **constant time**.
4. Reject if `|now - t| > 300` seconds (replay protection).

Node.js:

```js
import crypto from "node:crypto";

export function verifyEpay(rawBody, header, secret, toleranceSeconds = 300) {
  const parts = Object.fromEntries(header.split(",").map(p => p.trim().split("=", 2)));
  const t = Number(parts.t);
  if (!t || Math.abs(Date.now() / 1000 - t) > toleranceSeconds) return false;
  const expected = crypto.createHmac("sha256", secret).update(`${t}.${rawBody}`).digest("hex");
  return parts.v1?.length === expected.length &&
    crypto.timingSafeEqual(Buffer.from(parts.v1), Buffer.from(expected));
}
```

Java:

```java
boolean ok = zw.epay.core.webhook.WebhookSigner.verify(secret, header, rawBody,
        Instant.now().getEpochSecond(), 300);
```

## 4. Respond and handle retries

- Return any **2xx** within **10 seconds**. Do slow work after responding (queue it).
- Non-2xx responses, timeouts and connection errors are retried with exponential backoff
  (1, 2, 4 … minutes, capped at 24 hours) for **12 attempts**, then marked `FAILED`. You can resend a
  failed delivery from the replay endpoint.
- Redirects are **not** followed.
- Delivery is **at least once**: the same event can arrive more than once. De-duplicate on `id`.
- Events may arrive out of order. Use `created` and the object's `status`, or fetch the latest
  state from the API, rather than assuming order.

## 5. Security notes

- e-Pay only sends to public addresses. Endpoints that resolve to private, loopback, link-local or
  cloud-metadata addresses are refused at send time.
- The old `/api/v1/gateway/webhooks/prepare` and `/deliver` endpoints and per-checkout
  `webhookUrl` were removed: they let any caller make e-Pay send requests to arbitrary hosts.
