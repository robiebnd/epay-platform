# e-Pay Administrator Access Runbook

## Purpose

This runbook describes the controlled, audited process for granting operational access. Public registration creates a `CUSTOMER` identity and must never expose a role-selection field.

## Role mapping

The JWT filter resolves the account from `epay_identity.users` on each request and derives its Spring Security authority from the persisted `user_type`. Only active accounts are authenticated. The API does not accept a role claim from the browser.

Privileged routes currently use these role names:

- `ADMIN`: administrative overview and admin APIs.
- `OPERATIONS`: settlement and provider operations.
- `RISK`: risk decision endpoints.
- `CUSTOMER`: standard customer identity.

Role names are stored without the `ROLE_` prefix; Spring authorities are constructed server-side.

## Provisioning policy

1. Obtain documented approval from the system owner and verify the employee's identity through the organisation's established process.
2. Use a restricted DBA connection or an approved deployment procedure. Do not expose role elevation through public registration or a customer-facing endpoint.
3. Select the existing user by exact user number and verify the account owner and status before changing anything.
4. Promote only the approved account by setting `user_type` to the approved role. Do not change the status as a side effect.
5. Record the approver, operator, ticket/reference, timestamp and before/after role in the organisation's protected change log.
6. Have a second authorised person verify the resulting role and test access.
7. Revoke access promptly when duties change or employment ends.

Example SQL template for a DBA-reviewed change (replace the placeholder with the exact approved user number; do not run without approval):

```sql
BEGIN;

SELECT user_number, user_type, status
FROM epay_identity.users
WHERE user_number = '<APPROVED-USER-NUMBER>'
FOR UPDATE;

-- Execute only after independently confirming the selected identity and approval:
UPDATE epay_identity.users
SET user_type = 'ADMIN', updated_at = now()
WHERE user_number = '<APPROVED-USER-NUMBER>'
  AND status = 'ACTIVE'
  AND user_type <> 'ADMIN';

-- Verify the row and change record before committing.
SELECT user_number, user_type, status
FROM epay_identity.users
WHERE user_number = '<APPROVED-USER-NUMBER>';

COMMIT;
```

Use `OPERATIONS` or `RISK` instead of `ADMIN` when that is the approved least-privilege role. In production, perform the change through the approved audited DBA workflow; do not copy and execute the template blindly. Restrict and monitor database write access.

## Acceptance checks

- A customer JWT receives `403 Forbidden` on `GET /api/v1/admin/overview` and `GET /api/v1/admin/users`.
- An active administrator JWT can read both endpoints.
- An inactive or missing identity cannot authenticate even if a token/session is otherwise presented.
- A customer cannot access settlement endpoints; only `ADMIN` and `OPERATIONS` can.
- No endpoint allows a user to change their own `user_type`.
- Verify these cases in automated integration tests and against a disposable test database before production deployment.

## Current admin scope

The admin overview and account directory are read-only. Account suspension, manual transaction intervention, refunds, settlement actions, role management and audit exports remain disabled until their service-layer authorisation, audit trail, tests and approval workflows are implemented.
