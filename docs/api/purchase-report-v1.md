# Purchase and report API v1

All endpoints are exposed through the API Gateway. Set the same `JWT_SECRET` (at least 32 characters) in the gateway, Auth, Purchase, and Report services. Login verifies the BCrypt hash stored in `auth.Users`; the placeholder hashes in `02_seed_data.sql` are intentionally unusable and must be replaced with real hashes.

Authenticated requests use `Authorization: Bearer <accessToken>`. Requests scoped to one branch must also send `X-Branch-Id`. The gateway and the receiving service both verify the token. Non-admin users are limited to branch IDs and permissions embedded in the token; the token expires after 30 minutes.

## Debt and payments

| Method | Path | Access |
|---|---|---|
| GET | `/api/v1/purchase/debts` | `PURCHASE_MANAGE`; optional `supplierId`, `branchId`, `fromDate`, `toDate`, `status`, `page`, `size`; Admin may omit branch, other roles require an assigned `X-Branch-Id` |
| GET | `/api/v1/purchase/debts/{supplierId}` | Same; optional `branchId`, `fromDate`, `toDate`, `status=UNPAID|PARTIALLY_PAID|PAID|CREDIT` |
| GET | `/api/v1/purchase/debts/{supplierId}/transactions` | `PURCHASE_MANAGE`; paged receipt, supplier-return, and allocated-payment movements |
| GET | `/api/v1/purchase/payments` | Admin only |
| GET | `/api/v1/purchase/payments/{paymentId}` | Admin only; optional branch scope |
| POST | `/api/v1/purchase/payments` | Admin only; requires `Idempotency-Key` |

Debt is calculated from approved receipts minus approved supplier returns and allocated payments. Date filters apply to all three movements, so the resulting balance is the net activity in that date window; without dates it is the current balance. Chain-wide queries aggregate branches into one supplier row. Branch-level responses include one row per supplier/branch. Supplier identity is returned by ID; clients resolve names through Catalog rather than Purchase querying Catalog-owned tables.

Payment JSON:

```json
{
  "supplierId": 1,
  "branchId": 2,
  "amount": 250000,
  "paymentMethod": "BANK_TRANSFER",
  "note": "Invoice settlement"
}
```

`branchId` may be omitted by an Admin to pay chain-wide debt. Chain-wide payments are allocated in ascending branch ID order, up to each branch's outstanding balance. Payments exceeding the selected debt are rejected. The unique database idempotency key returns the original payment for an identical retry and returns `409 IDEMPOTENCY_CONFLICT` if the key is reused with a different payload.

Payment totals are persisted in `purchase.SupplierPayments`; branch allocation rows are stored in `purchase.SupplierPaymentAllocations`. Run [`05_purchase_financial_migration.sql`](../database/05_purchase_financial_migration.sql) on an existing database. It backfills branch-specific payments. If legacy chain-wide payments have no allocation, the migration commits the schema and branch-payment backfill, then fails explicitly. Insert finance-approved rows into `purchase.SupplierPaymentAllocations` (their amounts must sum to the original payment amount) and rerun the migration; it never assigns those payments arbitrarily.

## Purchase price checks

`POST /api/v1/purchase/receipts/price-check` requires `PURCHASE_MANAGE` and `X-Branch-Id`. It validates positive quantities, lot dates, duplicate drug/lot pairs in the submitted receipt, and compares each unit cost to the weighted average of approved history (same supplier first, otherwise all suppliers). `PURCHASE_PRICE_WARNING_THRESHOLD_PERCENT` configures the default 30% increase threshold. `NO_HISTORY` and `NO_BASELINE` are returned as explicit warnings.

The current checkout has no receipt create/update/approval workflow. This endpoint provides the validation contract for the receipt UI, but cannot itself enforce a warning during a future save/approval operation until that workflow calls the same validation before persisting or approving a receipt.

## Reports

| Method | Path | Access |
|---|---|---|
| GET | `/api/v1/reports/purchases` | `REPORT_VIEW`; supports `supplierId`, `branchId`, `fromDate`, `toDate`, `groupBy=supplier|branch|day|month`, `page`, and `size` |
| GET | `/api/v1/reports/supplier-debts` | `REPORT_VIEW`; delegates to Purchase through Consul and preserves branch/date filters |

Purchase summaries include approved receipt counts, total receipt amount, and base quantity; detailed results are paged at receipt-line level. The current schema has no discount or VAT fields, so those amounts are not fabricated in the response.

Success responses use `{ "success": true, "data": ... }`; errors use `{ "success": false, "error": { "code": ..., "message": ... } }`. Pagination metadata reports `page`, `size`, `totalItems`, and `totalPages`.
