# Shopizer on Azure

Bicep templates for the Shopizer backend. There is no database password: the application logs in to
MySQL with the Microsoft Entra token of its managed identity.

| Module | Resources |
|---|---|
| `network` | Virtual network, private DNS zone for MySQL |
| `identities` | Managed identities for the application, the MySQL administrator and the MySQL server |
| `mysql` | Azure Database for MySQL Flexible Server: private access, TLS, password logins disabled |
| `database-user-job` | Job that creates the MySQL user of the application |
| `container-environment`, `container-app` | Azure Container Apps |
| `registry` | Container registry, pulled with the managed identity |
| `key-vault` | JWT signing key and AES key |
| `storage` | NFS file share for product images, content and downloads |
| `monitoring` | Log Analytics workspace |

## Validate

```
./infra/validate.sh                        # lint, compile, security rules; offline, also runs in CI
./infra/validate.sh --azure <rg> dev       # also asks Azure and shows the changes; deploys nothing
```

Needs `jq` and the [Bicep CLI](https://aka.ms/bicep-install) or Azure CLI.

## Deploy

You need `Contributor` and `Role Based Access Control Administrator` (or `Owner`) on the resource group.

```
RG=rg-shopizer-dev
az group create --name $RG --location westeurope

# Keep both values and reuse them for every deployment. With another SHOPIZER_SECRET_KEY, credentials
# already stored in the database cannot be decrypted.
export SHOPIZER_JWT_SECRET=$(openssl rand -hex 32)
export SHOPIZER_SECRET_KEY=$(openssl rand -hex 16)

# A new database contains the admin user admin@shopizer.com with the password "password".
# Only allow your own address until you have changed it.
export SHOPIZER_ALLOWED_IPS=<your ip>/32

# 1. Everything except the application
az deployment group create --name shopizer --resource-group $RG --parameters infra/parameters/dev.bicepparam

# 2. Database user (check the result with: az containerapp job execution list)
output() { az deployment group show --name shopizer --resource-group $RG --query "properties.outputs.$1.value" --output tsv; }
az containerapp job start --resource-group $RG --name $(output databaseUserJobName)

# 3. Image
./mvnw clean install
az acr build --registry $(output registryName) --image shopizer:3.2.7 sm-shop

# 4. Application
export SHOPIZER_IMAGE=$(output registryLoginServer)/shopizer:3.2.7
az deployment group create --name shopizer --resource-group $RG --parameters infra/parameters/dev.bicepparam
output applicationUrl
```

Later releases only need steps 3 and 4. Always set `SHOPIZER_IMAGE` and `SHOPIZER_ALLOWED_IPS`: without
`SHOPIZER_ALLOWED_IPS` the application is open to everyone.

## Good to know

- The application runs with exactly one replica. Its Hibernate cache and file store are local to the process.
- Hibernate creates and updates the schema at startup (`DB_HBM2DDL_AUTO`, default `update`).
- Search is off. Azure has no managed OpenSearch; see
  `sm-core/src/main/resources/profiles/azure/shopizer-core.properties` to connect your own.
- To use the `azure` profile from a machine in the virtual network, set `AZURE_MYSQL_MANAGED_IDENTITY=false`
  to log in with your `az login` user.
- The MySQL API requires an administrator password. Each deployment sets a random one that nobody sees,
  and `aad_auth_only` makes it useless.
