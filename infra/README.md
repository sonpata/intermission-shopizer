# Azure infrastructure

| Resource | Purpose |
|---|---|
| Azure Database for MySQL Flexible Server 8.4 | Database. Microsoft Entra sign-in only, private endpoint |
| Container Apps environment and app | Runs `sm-shop` (one replica) |
| Container Registry | Image store, pulled with managed identity |
| Premium Azure Files (NFS) | `/files`: product images and downloads |
| Virtual network, private endpoints, private DNS | Private traffic to MySQL and storage |
| Two user-assigned identities | One for the app, one for the MySQL server |
| Log Analytics | Container and MySQL logs |

## Passwordless database access
The `azure` Spring profile uses the `azure-identity-extensions` MySQL plugin, which
sends a managed identity token instead of a password. Password sign-in is turned off
on the server (`aad_auth_only`).

## Deploy
Prerequisites:
- `az` signed in with Owner, or Contributor plus User Access Administrator, on the resource group
- `mysql` 8 client, JDK 11
- After the first run of step 1, the identity `id-<prefix>-mysql` needs the Microsoft Graph
  application permissions `User.Read.All`, `GroupMember.Read.All` and `Application.Read.All`,
  granted by a Privileged Role Administrator. Without them, Entra sign-ins to MySQL can fail.
  If the database user step fails, grant them and run the script again.

```bash
./mvnw clean install
az group create --name rg-shopizer --location westeurope
./infra/scripts/deploy.sh rg-shopizer
```

## Validate
```bash
./infra/validate.sh               # compile and lint, no sign-in needed
./infra/validate.sh rg-shopizer   # plus Azure preflight validation and what-if
```
CircleCI runs the offline check in the `validate-infra` job.

## Security notes
Ingress is internal by default. Before setting `EXTERNAL_INGRESS=true`, fix what the
application ships with: the JWT secret (`authentication.properties`), the encryption key
(`secretKey` in `shopizer-core.properties`) and the default administrator account.

## Limits
- One replica: cache and file store are local to the instance.
- The schema is still created by Hibernate (`hbm2ddl.auto=update`); there are no migration scripts.
- Search (OpenSearch) is not provisioned; indexing is off (`search.noindex=true`).
- No existing data is migrated.
