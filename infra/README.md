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
administrators, the Shopizer secret key (16 digits) and a JWT signing secret. Both secrets are
read from the environment and are never written to the repository.

```bash
az group create -n rg-shopizer -l canadacentral

# 1. Compile, lint and check parameters (no Azure access needed)
az bicep lint --file infra/main.bicep
az bicep build --file infra/main.bicep --stdout > /dev/null
export SHOPIZER_SECRET_KEY=<16 digits>
export JWT_SECRET=<random value, at least 32 characters>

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

After the deployment, two more one-time steps are needed:

1. **Grant the MySQL Entra lookup identity directory-read permissions.** The identity
   `<namePrefix>-mysql-entra-id` (see the deployment) needs Microsoft Graph application permissions
   so the server can resolve Entra principals. The exact permission set is in Microsoft's Entra
   setup guide for MySQL Flexible Server; I have not verified it. Grant admin consent in Entra ID.
2. **Run the SQL** in `infra/db/create-entra-app-user.sql` as the Entra administrator (above).

Email: the sender address is set per store in the Shopizer admin (the `fromEmail` of each
message). With the Azure-managed domain, the sender must use that domain. Copy the managed domain
shown in the Azure portal under the Email Communication Service's Domains, not an arbitrary address.

The app image `shopizerecomm/shopizer:3.2.7` must be built from the current code (Java 21).
See "Known issues" below.

## Validation in CI

`validate-infra` in `.circleci/config.yml` runs `bicep lint`, `bicep build` for every module, and
`bicep build-params`. It needs no Azure credentials. `what-if` is not run in CI, because it needs
an Azure login (OIDC is the usual approach).

## Known issues and follow-ups

- **Image base (fixed, not built here).** `sm-shop/Dockerfile` now uses `eclipse-temurin:21-jre`
  to match the Java 21 build. The image has not been built or run in this environment. The
  Dockerfile still copies `SALESMANAGER.h2.db` into the image. That is the image's default H2
  database, and the `azure` profile does not use it.
- **JWT_SECRET (fixed).** The `azure` profile loads `authentication.properties`, which needs
  `JWT_SECRET`. It is now an App Service setting, passed as a secure parameter.
- **Hibernate dialect.** The `azure` profile uses `MySQLDialect`. Hibernate 6 no longer ships
  `MySQL5InnoDBDialect`, which the other profiles still reference. The class is absent from
  Hibernate 6.6.53 (checked in the jar), so those profiles would fail with a `ClassNotFoundException`.
  I observed this only under `azure`, not under the other profiles. Not fixed here.
- **Blob and ACS still use connection strings** stored as app settings. Moving them to Key
  Vault references or managed-identity RBAC would remove those secrets.
- **Schema management.** The `azure` profile keeps `hibernate.hbm2ddl.auto=update` like the
  other profiles. A migration tool would be safer for production.
- **MySQL Entra administrator (addressed, unverified).** The administrator resource now uses
  `identityResourceId` set to the dedicated `<namePrefix>-mysql-entra-id` identity, which the
  server also has. The property set matches Microsoft's `2023-12-30` reference. Whether the
  deployment needs more than this is unverified.
- **Unverified in this environment.** The Bicep CLI could not be installed here, so the
  templates have not been compiled or checked by `what-if` against Azure. Also unverified: the
  private DNS zone name for the private MySQL endpoint, and the Graph permission set above.
- The `azure` profile is Spring-side only. The Java build compiles with the new dependency
  (`azure-identity-extensions` 1.3.1). A live connection test needs an Azure MySQL server, which
  was not available here.
