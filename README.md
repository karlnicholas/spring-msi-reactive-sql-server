# spring-msi-reactive-sql-server

A Spring Boot demonstration of a reactive REST API on Azure SQL Database using Azure Managed Identity (MSI) with the [mssqllib](http://www.mssqllib.org) R2DBC driver.

[mssqllib](http://www.mssqllib.org) is a public-domain R2DBC driver for SQL Server. It speaks TDS over JDK NIO sockets and Reactor. This project depends on [`org.mssqllib.r2dbc.mssql:r2dbc-mssql:1.0.5-SNAPSHOT`](http://www.mssqllib.org). Managed Identity token acquisition is built into the driver (`IDENTITY_ENDPOINT`/`IDENTITY_HEADER` on App Service & Container Apps, or IMDS `169.254.169.254` on VMs & ACI)—there is no MSAL, Azure Identity SDK, or JDBC dependency.

## What the demo does

The HTTP stack is WebFlux. Queries go through `DatabaseClient` from `spring-boot-starter-r2dbc` and the mssqllib driver. The API is create, read, update, and delete on `dbo.demoreactive`, plus diagnostic and Spring Boot Actuator endpoints for verifying the Azure Managed Identity host environment, authenticated SQL principal, SPID, health, and R2DBC pool state.

`SchemaInitializer` creates `dbo.demoreactive` over R2DBC on startup if it does not exist (`app.schema.init=true`), avoiding Flyway/JDBC so no `mssql-jdbc` or `msal4j` dependency is needed.

## Prerequisites

- Java 21
- An Azure SQL Database with a Microsoft Entra Administrator configured
- An Azure compute host with Managed Identity enabled (Azure Container Apps, App Service, ACI, or VM) that can reach `<server>.database.windows.net:1433`

Managed Identity tokens are minted by the Azure host itself—this application cannot authenticate to Azure SQL with Managed Identity from a local workstation.

## One-time Azure SQL setup

Connect to your Azure SQL database as the **Microsoft Entra Administrator** and run `sql/setup-azure.sql` (replacing `<managed-identity-name>` with the Azure resource name for system-assigned MI, or the User-Assigned Managed Identity name for user-assigned MI):

```sql
CREATE USER [<managed-identity-name>] FROM EXTERNAL PROVIDER;
ALTER ROLE db_owner ADD MEMBER [<managed-identity-name>];
```

## Build and deploy

Package the Spring Boot fat jar locally (resolving `r2dbc-mssql:1.0.5-SNAPSHOT` from your local Maven repo):

```text
mvnw clean package
```

Then deploy either:

- **Container (Azure Container Apps / ACI):** build and push `Dockerfile` to Azure Container Registry (`docker build -t <acr>.azurecr.io/spring-msi-reactive-sql-server:latest .`)
- **App Service:** deploy `target/spring-msi-reactive-sql-server-0.0.1-SNAPSHOT.jar` directly (`az webapp deploy`)

Configure these app settings / environment variables on the Azure host:

```text
AZURE_SQL_HOST=<your-server>.database.windows.net
AZURE_SQL_DATABASE=<your-database>
# Optional: set only when using a user-assigned Managed Identity
AZURE_MSI_CLIENT_ID=<user-assigned-identity-client-id>
```

## Verify the deployed Azure service remotely

From your workstation, run the remote smoke test against the deployed URL:

```text
mvnw test -Dtest=DeployedMsiSmokeTests -Dapp.baseUrl=https://<your-deployed-host>
```

Or check endpoints directly with `curl`:

```text
curl https://<your-deployed-host>/diagnostics/env

curl https://<your-deployed-host>/diagnostics/db

curl https://<your-deployed-host>/diagnostics/pool

curl https://<your-deployed-host>/actuator/health

curl https://<your-deployed-host>/actuator/metrics/r2dbc.pool.acquired

curl -i -X POST https://<your-deployed-host>/demoreactive -H "Content-Type: application/json" -d "{\"note\":\"hello\"}"
```

`/diagnostics/db` returns the SQL Server principal (`SUSER_SNAME()`), database name, SPID, and boolean-only flags showing whether `IDENTITY_ENDPOINT`/`IDENTITY_HEADER` (App Service / Container Apps) or IMDS is active. Neither `IDENTITY_HEADER` nor any JWT is ever logged or returned.

## Local tests

`mvnw test` runs offline without Azure:
- `DemoReactiveControllerTests`: WebFlux slice test for `/demoreactive`.
- `SpringMsiContextTests`: starts the Spring Boot context with `app.schema.init=false` to verify `r2dbc-mssql` (`ActiveDirectoryManagedIdentity`), `r2dbc-pool`, `/diagnostics/env`, and `/diagnostics/pool` wire cleanly.

## The driver in this project

`application.properties` configures Managed Identity directly on the R2DBC URL:

```text
spring.r2dbc.url=r2dbc:mssql://${AZURE_SQL_HOST:localhost}:1433/${AZURE_SQL_DATABASE:demoreactive}?authentication=ActiveDirectoryManagedIdentity&trustServerCertificate=true
```

`MsiR2dbcConfiguration` optionally sets `TdsLibOptions.MSI_CLIENT_ID` when `AZURE_MSI_CLIENT_ID` is non-blank. System-assigned Managed Identity needs no customizer or credentials at all.

Keep `io.r2dbc:r2dbc-mssql` off this classpath. `reactor-core` is excluded from `r2dbc-mssql` so Spring Boot's Reactor BOM wins.

More Spring Boot wiring and authentication details are on [mssqllib.org](http://www.mssqllib.org/spring.html).
