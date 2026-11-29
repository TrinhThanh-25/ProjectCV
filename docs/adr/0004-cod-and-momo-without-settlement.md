# ADR-0004: COD and MoMo payments, no seller settlement

- Status: Accepted
- Date: 2026-11-29

## Context
The project needs realistic payment flows (webhooks, idempotency, timeouts) without taking on payout and KYC complexity.

## Decision
- Cash on delivery and MoMo (sandbox), behind a `PaymentProvider` port in the `payment` module.
- No seller settlement: no ledger, no payouts.
- A payment records which checkout and orders it belongs to.

## Rejected alternatives
- **Simulated gateway only:** a weaker demonstration than a real provider in sandbox mode.
- **Ledger-based settlement:** extra scope with little portfolio value at this stage.
- **Real payouts (Stripe Connect):** KYC and onboarding flows far beyond scope.
