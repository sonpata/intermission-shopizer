# Shopizer infrastructure (Azure, Bicep)

Everything the `azure` Spring profile needs, as Bicep:

| Resource | Module | Purpose |
|---|---|---|
| Virtual network, 2 delegated subnets, private DNS zone | `modules/network.bicep` | Private access to MySQL, VNet integration for the app |
| Azure Database for MySQL Flexible Server (8.0, Entra-only auth) + `SALESMANAGER` database | `modules/mysql.bicep` | Application database, passwordless |
| Storage account | `modules/storage.bicep` | CMS files (`config.cms.method=azure`) |
| Communication Services + Email (Azure-managed domain) | `modules/communication.bicep` | Transactional email (`config.emailSender=acs`) |
| App Service plan (Linux) + Web App (container) | `modules/app.bicep` | Runs the shop image with the `azure` profile |
| User-assigned managed identity | `main.bicep` | Passwordless DB login; its name is the MySQL user |

## Passwordless database access

- MySQL has `passwordAuth: Disabled`. There is no database password anywhere.
- The app's JDBC URL uses `com.azure.identity.extensions.jdbc.mysql.AzureMysqlAuthenticationPlugin`
  (`sm-shop/src/main/resources/profiles/azure/database.properties`). It gets an Entra token
  from the app's managed identity (`AZURE_CLIENT_ID` is set for it).
- The Entra user in MySQL is created with `infra/db/create-entra-app-user.sql`. Bicep cannot
  create database users, so this is a one-time manual step.

## Deploy

Prerequisites: Azure CLI with Bicep (`az bicep install`), an Entra group for the MySQL
administrators, and the Shopizer secret key (16 digits).

```bash
az group create -n rg-shopizer -l canadacentral

# 1. Compile, lint and check parameters (no Azure access needed)
az bicep lint --file infra/main.bicep
az bicep build --file infra/main.bicep --stdout > /dev/null
export SHOPIZER_SECRET_KEY=<16 digits>

# 2. Validate against Azure: preview only, nothing is changed
az deployment group what-if -g rg-shopizer -f infra/main.bicep -p infra/main.bicepparam

# 3. Deploy
az deployment group create -g rg-shopizer -f infra/main.bicep -p infra/main.bicepparam
```

Then run the SQL once, connected as the Entra administrator. Replace `<APP_IDENTITY_NAME>` with
the `appIdentityName` output, which must match the `DB_USER` app setting. The script has the
connection steps in its header.

```bash
mysql -h <mysqlServerFqdn output> ... < infra/db/create-entra-app-user.sql
```

The app image `shopizerecomm/shopizer:3.2.7` must be built from the current code (Java 21).
See "Known issues" below.

## Validation in CI

`validate-infra` in `.circleci/config.yml` runs `bicep lint`, `bicep build` for every module, and
`bicep build-params`. It needs no Azure credentials. `what-if` is not run in CI, because it needs
an Azure login (OIDC is the usual approach).

## Known issues and follow-ups

- **Image base is out of date.** `sm-shop/Dockerfile` uses a Java 11 base image
  (`adoptopenjdk/openjdk11-openj9`), but the project now targets Java 21, so the jar will not run
  on it. The App Service deployment depends on this image; switch the base to a Java 21 image.
- **Blob and ACS still use connection strings** stored as app settings. Moving them to Key
  Vault references or managed-identity RBAC would remove those secrets.
- **Schema management.** The `azure` profile keeps `hibernate.hbm2ddl.auto=update` like the
  other profiles. A migration tool would be safer for production.
- **Unverified in this environment.** The Bicep CLI could not be installed here, so the
  templates have not been compiled or checked by `what-if` against Azure. Check these first when
  you run the commands above: the MySQL Entra admin resource (it may need an `identityResourceId`
  depending on the API version), and the private DNS zone name for the private MySQL endpoint.
- The `azure` profile is Spring-side only. The Java build compiles with the new dependency
  (`azure-identity-extensions` 1.3.1). A live connection test needs an Azure MySQL server, which
  was not available here.
