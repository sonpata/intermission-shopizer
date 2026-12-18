# Shopizer infrastructure (Azure, Bicep)

Everything the `azure` Spring profile needs, as Bicep:

| Resource | Module | Purpose |
|---|---|---|
| Virtual network, 2 delegated subnets, private DNS zone | `modules/network.bicep` | Private access to MySQL, VNet integration for the app |
| Azure Database for MySQL Flexible Server (8.0, Entra-only auth) + `SALESMANAGER` database | `modules/mysql.bicep` | Application database, passwordless |
| Storage account | `modules/storage.bicep` | CMS files (`config.cms.method=azure`) |
| Communication Services + Email (Azure-managed domain) | `modules/communication.bicep` | Transactional email (`config.emailSender=acs`) |
| Key Vault (RBAC) | `modules/keyvault.bicep` | Secrets: CMS and email connection strings, `SHOPIZER_SECRET_KEY`, `JWT_SECRET` |
| App Service plan (Linux) + Web App (container) | `modules/app.bicep` | Runs the shop image with the `azure` profile |
| User-assigned managed identities | `main.bicep` | App identity (passwordless DB login and Key Vault read). MySQL Entra lookup identity |

## Passwordless database access

- MySQL has `passwordAuth: Disabled`. There is no database password anywhere.
- The app's JDBC URL uses `com.azure.identity.extensions.jdbc.mysql.AzureMysqlAuthenticationPlugin`
  (`sm-shop/src/main/resources/profiles/azure/database.properties`), with `azure-identity-extensions`
  1.2.0, the version in Microsoft's passwordless guide. The plugin gets an Entra token from the
  app's managed identity (`AZURE_CLIENT_ID` is set for it).
- The Entra user in MySQL is created with `infra/db/create-entra-app-user.sql`. Bicep cannot
  create database users, so this is a one-time manual step.
- The MySQL server uses its own user-assigned identity (`<namePrefix>-mysql-entra-id`) for Entra
  lookups. Microsoft requires a user-assigned identity here.

## Secrets

No secret value is stored in app settings. Secrets live in Key Vault:

- `config-cms-azure-connection-string`, `config-email-acs-connection-string`,
  `shopizer-secret-key`, `jwt-secret`.
- The app identity has the **Key Vault Secrets User** role, which allows reading secrets only.
- App settings hold Key Vault references (`@Microsoft.KeyVault(SecretUri=...)`).

Secret values come from the environment at deploy time and are never committed.

## Deploy

Prerequisites: Azure CLI with Bicep (`az bicep install`), an Entra group for the MySQL
administrators, and two secrets exported in the shell: `SHOPIZER_SECRET_KEY` (at least 16
characters) and `JWT_SECRET` (at least 32 characters). Bicep rejects shorter values.

The deployer needs the **Key Vault Secrets Officer** role on the resource group, because the
template creates the secrets.

```bash
az group create -n rg-shopizer -l canadacentral

# 1. Compile, lint and check parameters (no Azure access needed)
az bicep lint --file infra/main.bicep
az bicep build --file infra/main.bicep --stdout > /dev/null
export SHOPIZER_SECRET_KEY=<16+ characters>
export JWT_SECRET=<32+ characters>

# 2. Validate against Azure: preview only, nothing is changed
az deployment group what-if -g rg-shopizer -f infra/main.bicep -p infra/main.bicepparam

# 3. Deploy
az deployment group create -g rg-shopizer -f infra/main.bicep -p infra/main.bicepparam
```

After the deployment, four one-time steps are needed.

1. **Grant the MySQL Entra lookup identity Microsoft Graph permissions** (admin consent required).
   The identity `<namePrefix>-mysql-entra-id` needs these application permissions:
   `User.Read.All`, `GroupMember.Read.All` and `Application.Read.All`. The alternative is the
   Directory Readers role. Source: Microsoft's
   [Entra authentication setup for MySQL Flexible Server](https://learn.microsoft.com/azure/mysql/flexible-server/how-to-azure-ad).
   A China-region Microsoft page lists only the first two, so check the current list in the
   Microsoft Graph permission reference before relying on this.
2. **Run the SQL** in `infra/db/create-entra-app-user.sql` as the Entra administrator. Replace
   `<APP_IDENTITY_NAME>` with the `appIdentityName` output. It must match `DB_USER`.
3. **Restart the app** once after the first deployment. The role assignment for Key Vault may not
   have propagated when the app first starts, so the references can fail until a restart.
4. **Email sender.** The sender address is set per store in the Shopizer admin (the `fromEmail` of
   each message). With the Azure-managed domain, use that domain, which the Azure portal shows
   under the Email Communication Service's Domains. Any other sender is rejected.

The app image `shopizerecomm/shopizer:3.2.7` must be built from the current code (Java 21).
See "Known issues" below.

## Validation in CI

`validate-infra` in `.circleci/config.yml` runs `bicep lint`, `bicep build` for every module, and
`bicep build-params`. It needs no Azure credentials. `what-if` is not run in CI, because it needs
an Azure login (OIDC is the usual approach).

## Known issues and follow-ups

- **Public blob access (open, needs a decision).** The storage account allows anonymous blob
  access. The CMS sets each container to anonymous read (`AzureBlobCacheManagerImpl`) and the
  storefront links files by their public URLs. A private container would need the app to serve
  every file, which changes the CMS URL design and needs testing against a live account. Not
  changed.
- **Compile and what-if (unverified).** The Bicep CLI could not be installed in the development
  environment, so the templates have not been compiled or checked by `what-if` against Azure.
  The MySQL Entra administrator properties follow the `2023-12-30` reference. The private DNS zone
  name is unverified.
- **Live database (unverified).** No Azure MySQL server was available, so the passwordless login
  and the Key Vault references have not been run end to end.
- **Dockerfile H2 copy (intentional).** `sm-shop/Dockerfile` still copies `SALESMANAGER.h2.db`
  into the image. That is the image's default H2 demo database. The `azure` profile does not use it.
- **Image build (not run).** The image uses `eclipse-temurin:21-jre`. It has not been built or run.
- **Hibernate dialect (other profiles).** The `azure` profile uses `MySQLDialect`. The other
  profiles reference `MySQL5InnoDBDialect`, which is absent from Hibernate 6.6.53 (checked in the
  jar), so they would fail with a `ClassNotFoundException`. Not changed.
- **Schema management.** The `azure` profile keeps `hibernate.hbm2ddl.auto=update` like the other
  profiles. A migration tool would be safer for production.
