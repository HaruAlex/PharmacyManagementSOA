# Run the SOA directly on Windows

This project intentionally does not use Docker or Docker Compose for local
integration testing.

## Prerequisites

1. Java 17 or later.
2. SBT 1.13 or later.
3. Consul 2.1 or later in `PATH` (`consul.exe`). Consul is downloaded separately
   and is not a Docker container.
4. SQL Server accessible at `127.0.0.1:1433`, or override `DATABASE_URL`,
   `DATABASE_USER`, and `DATABASE_PASSWORD` for the service processes.
5. PowerShell 5.1 or later.

## Start

```powershell
.\scripts\run-local.ps1
```

Defaults:

| Service | Port |
|---|---:|
| Consul | 8500 |
| Gateway | 9000 |
| Auth | 9001 |
| Catalog | 9002 |
| Inventory | 9003 |
| Purchase | 9004 |
| Sales | 9005 |

The script starts Consul with `consul agent -dev`, registers each Play service
with address `127.0.0.1`, and starts a one-instance topology.

Start extra instances, for example:

```powershell
.\scripts\run-local.ps1 `
  -CatalogPorts @(9002,9012)
```

The example above should not be run twice; it only demonstrates an array of
ports. Use one call:

```powershell
.\scripts\run-local.ps1 -CatalogPorts @(9002,9012)
```

Stop only the instance on port `9012`:

```powershell
.\scripts\run-local.ps1 -Stop -StopPort 9012
```

Set `-ServiceAddress` to a reachable IPv4 address if `127.0.0.1` is not the
address Consul uses in your network:

```powershell
.\scripts\run-local.ps1 -ServiceAddress 192.168.1.25
```

## Stop

```powershell
.\scripts\run-local.ps1 -Stop
```

The script stores process PIDs in `.run-local/` and log files in `logs/`.

## Stub

Start the config-only Gateway stub:

```powershell
.\scripts\run-local.ps1 -StartStub
```

The stub listens on port `9100`. The Gateway route is added in
`api-gateway/conf/application.stub.conf` and does not require Gateway Java code
changes.
