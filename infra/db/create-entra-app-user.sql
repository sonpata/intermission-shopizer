-- One-time setup of the passwordless database user for the Shopizer app.
--
-- Run ONCE after the Bicep deployment, connected as the Microsoft Entra administrator
-- (the group or user passed as mysqlAdminObjectId). Bicep cannot create database users,
-- so this is a manual, idempotent-by-hand step.
--
-- Replace <APP_IDENTITY_NAME> with the name of the user-assigned managed identity created
-- by the deployment (output "appIdentityName"). It must match the DB_USER app setting exactly.
--
-- Connect with an Entra token, for example:
--   az account get-access-token --resource-type oss-rdbms --query accessToken -o tsv
--   mysql -h <server-fqdn> --enable-cleartext-plugin --user "<admin-principal-name>" -p
-- (the token is used as the password; see the Azure MySQL Entra documentation)

CREATE AADUSER '<APP_IDENTITY_NAME>';

-- The shop runs hibernate.hbm2ddl.auto=update, so it needs DDL rights on its schema.
GRANT ALL PRIVILEGES ON SALESMANAGER.* TO '<APP_IDENTITY_NAME>'@'%';

FLUSH PRIVILEGES;
