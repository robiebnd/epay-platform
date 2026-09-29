# e-Pay Platform

Interoperable digital payments and financial infrastructure platform.

## Phase 1 — Financial Core

- Identity and authentication
- Customer and KYC
- Multi-currency wallet model
- Double-entry ledger
- Sandbox funding
- Wallet-to-wallet transfers
- Idempotency and concurrency protection
- Statements
- Audit trail
- Transactional outbox
- PostgreSQL + Flyway

### Financial rules

1. The ledger is the source of truth for money.
2. Posted financial history is immutable.
3. Every posted journal must balance debits and credits.
4. Every money-moving request must be idempotent.
5. Currency is explicit on every monetary amount.
6. Wallet balances are projections, not the accounting authority.

No production money movement is enabled by Phase 1.
