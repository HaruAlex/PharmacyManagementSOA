# Integration change log

## Giai đoạn 1 — Gateway và Consul

- Added a shared Consul registration module and health-based round-robin
  resolver under `shared/src/main/java/integration/consul`.
- Wired Gateway and the five in-scope services to shared Consul registration,
  container-resolvable addresses, runtime ports, unique default instance IDs,
  configurable health checks, and Play shutdown deregistration.
- Routed Gateway service discovery through the shared resolver and moved
  public service mapping and role policy to `api-gateway/conf/application.conf`.
- Preserved the approved public prefixes: `/api/auth`, `/catalog`,
  `/api/purchase`, `/api/inventory`, and `/api/sales`.
- Added Gateway JWT/role/branch validation, trusted identity forwarding,
  stable request IDs, upstream method/path/query/body/status handling, retry
  exclusion, standard error envelopes, and CORS for the public prefixes.
- Updated Auth-to-Catalog and Sales-to-Inventory clients to resolve healthy
  instances through Consul instead of fixed URLs.
- Đã thêm `.env.example` làm mẫu cấu hình biến môi trường (không commit mật khẩu/secret thật); đã xóa `docker-compose.yml` và `Dockerfile` theo quyết định của người dùng để chạy trực tiếp toàn bộ hệ thống trên máy local (Consul + SQL Server + Gateway + 5 service).
- Added focused Gateway and Auth tests, route contract documentation, new
  service instructions, and a smoke-test script.
- Gateway tests pass, including retry/no-instance, CORS preflight, and loading
  the config-only stub profile. Auth tests pass; Catalog, Purchase, Inventory,
  and Sales compile. The smoke script passes PowerShell syntax parsing only;
  it has not been run against live services.

Trạng thái kiểm tra Cổng Giai đoạn 1: người dùng quyết định không sử dụng Docker, chạy kiểm thử trực tiếp trên máy local (Consul v2.1.0 + SQL Server + Play/SBT).

## Ghi nhận Giai đoạn 1 — 2026-11-30

- Đổi `shared/src/main/java/integration/consul/ConsulServiceRegistration.java`
  để không đăng ký/deregister khi chạy test Play, đồng thời vẫn đăng ký thật
  và thêm stop hook trong môi trường runtime.
- Thêm hostname/container address compatibility cho health filter host
  whitelist của Gateway và các service trong phạm vi.
- Sửa compile mismatch trong `sales-service/app/clients/InventoryClient.java`
  bằng cách giữ route lookup/deduct FEFO ở trạng thái `UnsupportedOperationException`
  rõ ràng; implementation FEFO thuộc Giai đoạn 3, không bịa dữ liệu hoặc
  invoice ID giả.
- Cập nhật fixture `tests/gateway-stub/StubService.ps1` để instance ID dùng
  hostname/container address thay cho tên máy cố định.

The business endpoint mismatches documented in
[`INTEGRATION_AUDIT.md`](./INTEGRATION_AUDIT.md) remain for later integration
work. In particular, the Auth Catalog branch lookup path/response contract and
Sales Inventory operations still do not match the currently exposed service
routes; the clients now discover their destination through Consul, but their
business API contracts were not changed in this phase.
