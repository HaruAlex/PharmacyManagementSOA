# Gateway stub fixture

This optional test service demonstrates that a backend can be exposed without
changing Gateway Java code. It implements only `/health` and `/probe`, uses
`HttpListener`, and registers itself with local Consul. It is not a production
service and is not started by default.

Start the local stack with the Gateway-only stub route profile:

```powershell
.\scripts\run-local.ps1 -Stop
.\scripts\run-local.ps1 -StartStub
```

Verify it through the sole Gateway instance:

```powershell
.\scripts\test-phase1-gateway.ps1 -CheckStub
```

The only stub-specific Gateway changes are the route and role entries in
`api-gateway/conf/application.stub.conf`. Requests use Gateway port `9000` and
Consul service `gateway-stub` at port `9100`. The fixture has no route matching
or authentication code. Stop the stack with `.\scripts\run-local.ps1 -Stop`.
