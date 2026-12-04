# Cash-out and notifications acceptance checklist

This checklist covers the native mobile cash-out and notification journeys. The app must remain explicitly labelled as a sandbox until an authorised agent payout operation and a real push-delivery provider have been verified end to end.

## Current mobile integration points

- Customer home: **Cash-out** opens the withdrawal request flow.
- Customer withdrawal: creates a request, displays its reference/QR, lists previous requests, and supports cancellation where the backend permits it.
- Agent redemption: the QR scanner routes `epay://withdrawal/<reference>` to the agent cash-out redemption screen. An authorised agent account is required by the API.
- Notification centre: the home bell opens the inbox, refreshes from `GET /api/v1/notifications`, supports marking one item read and marking all read.
- Push registration: when an EAS project ID is configured and notification permission is granted, the mobile app obtains an Expo push token and registers it through `POST /api/v1/notifications/device`.

## Required verification before calling this complete

### Customer cash-out
- [ ] Cash-out is visible on the home screen and opens the withdrawal flow.
- [ ] Invalid amounts, insufficient available balance, missing PIN, and expired sessions are handled clearly.
- [ ] Repeating a request with the same idempotency key does not reserve funds twice.
- [ ] A successful request shows its reference/QR and an accurate pending status.
- [ ] Cancellation or expiry releases the reservation exactly once.
- [ ] The app refreshes wallet balance and history after every confirmed state change.

### Agent redemption
- [ ] A non-agent account cannot list or redeem cash-outs.
- [ ] Only a 4–6 digit PIN passes client-side validation; the server must independently validate the agent's PIN and permissions.
- [ ] Unknown, expired, cancelled, already redeemed, or otherwise ineligible references cannot be paid twice.
- [ ] Concurrent redemption attempts cannot create duplicate settlements.
- [ ] The UI clearly states that the current sandbox flow records a simulated settlement and does not confirm physical cash disbursement.

### In-app notifications
- [ ] Backend events create notifications only after the corresponding transaction state is committed.
- [ ] Incoming/outgoing transfers, withdrawal created/completed/cancelled/expired, failed or reversed transactions, and security events have correct recipient, category, and resource reference.
- [ ] The inbox and unread count match the server response after refresh and after read operations.
- [ ] Mark-one-read and mark-all-read are authorised, idempotent, and survive app restart.
- [ ] Duplicate event delivery does not create duplicate user-visible notifications.
- [ ] Notification failures do not roll back or change a financial transaction's outcome.

### Push notifications
- [ ] Configure the EAS project ID and Android/iOS push credentials for the target environment.
- [ ] Permission denial and token-registration failures leave the in-app inbox usable.
- [ ] Device tokens are associated with the authenticated user and can be revoked/rotated.
- [ ] Provider failures are retried safely and observable; push delivery is not treated as proof that the user received or read an alert.
- [ ] Verify foreground, background, and terminated-app delivery on physical devices.

## Release gate

Run the backend test suite, mobile TypeScript check (`npm run typecheck`), and Android bundle/build. Then execute the scenarios above against a clean sandbox with at least two customers and one separately provisioned agent. Do not describe cash-out as real physical payout or push delivery as production-ready until the operational and provider checks pass.
