# Purchase service integration APIs

Purchase owns and writes only the `purchase` schema. It validates foreign references
through the owning services and sends inventory movements to Inventory Service; it
does not query or update `auth`, `catalog`, or `inventory` tables itself.

## Internal APIs called through Consul

These endpoints are for service-to-service calls and should be reached through
service discovery, not through the public API Gateway. The Gateway rejects
`/internal/*` paths for Auth, Catalog, and Inventory.

| Service | Method and path | Purpose |
|---|---|---|
| Auth | `GET /internal/users/{id}/exists` | Validate an active user |
| Catalog | `GET /internal/suppliers/{id}/exists` | Validate an active supplier |
| Catalog | `GET /internal/branches/{id}/exists` | Validate an active branch |
| Catalog | `GET /internal/drugs/{id}/exists` | Validate an active drug |
| Inventory | `GET /internal/lots/{id}` | Return lot ownership and originating receipt detail |
| Inventory | `POST /internal/purchase-receipts/{id}/receive` | Apply an approved receipt to stock |
| Inventory | `POST /internal/supplier-returns/{id}/confirm` | Deduct returned lots from stock |

Reference checks return `{"exists": true|false}`. Inventory lot lookup returns
`{"data":{"lotId":...,"branchId":...,"drugId":...,"purchaseReceiptDetailId":...}}`.
Receipt and supplier-return movement requests include `branchId`, `createdBy`, and
their `details` array.

Inventory movements are transactional and idempotent by transaction type and
purchase reference. Purchase updates its own status after Inventory confirms the
movement. If the response is lost between those steps, retry the same transition:
Inventory recognizes the completed movement and Purchase can finish its status
update without applying stock twice. During this interval the receipt is
`APPROVAL_PENDING` or the supplier return is `CONFIRMATION_PENDING`; repeat the
same approval/confirmation request to resume it.

For an existing database, run `docs/database/05_service_boundary_migration.sql`
after the schema has been created. Fresh databases get the same service-boundary
constraints and idempotency index from `01_create_tables.sql`.