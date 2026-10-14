# e-Pay notifications

## In-app notification inbox

The authenticated mobile client uses:

- `GET /api/v1/notifications` — returns the latest 100 items and an unread count.
- `POST /api/v1/notifications/{id}/read` — marks one notification as read for the signed-in user.
- `POST /api/v1/notifications/read-all` — marks the latest 100 notifications as read.
- `POST /api/v1/notifications/device` — registers an Expo push token for the signed-in user.

The inbox is backed by PostgreSQL migrations V36 and V37. Notification ownership is tied to the authenticated user; a user cannot mark another user's notification as read.

## Current notification events

- Completed wallet transfers notify the sender.
- The recipient receives a money-received notification.
- Cash-out request, cancellation, redemption and expiry create account notifications.
- The mobile home bell shows the unread count, and the inbox supports marking items read.

Cash-out redemption remains a sandbox simulation. Its notification explicitly says no physical cash payout was made.

## Push delivery requirements

The backend sends registered Expo push tokens through Expo's push service. The mobile app uses `expo-notifications` and registers a token only when an EAS project ID is present in `expo.extra.eas.projectId` or the Expo EAS configuration. The app now supports injecting the real project ID through `mobile/app.config.js`. Link the mobile project to its EAS project (`cd mobile` then `npx eas init`), then set `EXPO_PUBLIC_EAS_PROJECT_ID` to the actual project UUID in the environment used for the native build. Do not use a placeholder UUID. The ID can also be configured in `expo.extra.eas.projectId` once the project has been linked. Until a real ID is configured, push-token registration is intentionally skipped.

Remote push notifications require an EAS-linked development/production build; Expo Go on Android does not support remote push delivery. The in-app inbox remains usable without push registration. Once the real project ID is configured, rebuild the native app and grant notification permission on the device. Verify registration by checking that `POST /api/v1/notifications/device` returns `{ "registered": true }`; then create a supported notification event and confirm both the inbox item and device push arrive.

Push delivery failures are logged and do not roll back financial transactions or persisted inbox notifications.
