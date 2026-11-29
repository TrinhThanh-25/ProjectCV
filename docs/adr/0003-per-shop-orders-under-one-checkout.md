# ADR-0003: One checkout produces one order per shop

- Status: Accepted
- Date: 2026-11-29

## Context
The system is multi-vendor, so a buyer's cart can contain items from several shops.

## Decision
- A **Checkout** holds the buyer, the total payment, and any platform-level voucher.
- It splits into one **Order** per shop. Each order has its own lifecycle, shipping fee, shop voucher, cancellation, and refund.
- One payment covers the whole checkout.
- The cart is shown grouped by shop.

## Rejected alternatives
- **One mixed order:** shops share one order, so per-shop status, cancellation and refunds get tangled.
- **A separate checkout per shop:** poor buyer experience, and platform-wide vouchers become impossible.
