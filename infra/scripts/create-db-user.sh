#!/usr/bin/env bash
# Creates the MySQL user for the app's managed identity. Safe to run again.
# Public access is opened for this machine's IP only while the script runs.
# Usage: infra/scripts/create-db-user.sh <resource-group>
set -euo pipefail
RG="${1:?usage: create-db-user.sh <resource-group>}"
output() { az deployment group show -g "$RG" -n shopizer --query "properties.outputs.$1.value" -o tsv; }

SERVER="$(output mysqlServerName)"
FQDN="$(output mysqlFqdn)"
DB="$(output databaseName)"
DB_USER="$(output databaseUser)"
CLIENT_ID="$(output appIdentityClientId)"
ADMIN="${MYSQL_ADMIN_LOGIN:-$(az ad signed-in-user show --query userPrincipalName -o tsv)}"
MY_IP="${MY_IP:-$(curl -fsS https://api.ipify.org)}"
RULE=create-db-user

cleanup() {
  az mysql flexible-server firewall-rule delete -g "$RG" -n "$SERVER" --rule-name "$RULE" --yes --output none || true
  az mysql flexible-server update -g "$RG" -n "$SERVER" --public-access Disabled --output none
}
trap cleanup EXIT
az mysql flexible-server update -g "$RG" -n "$SERVER" --public-access Enabled --output none
az mysql flexible-server firewall-rule create -g "$RG" -n "$SERVER" --rule-name "$RULE" \
  --start-ip-address "$MY_IP" --end-ip-address "$MY_IP" --output none

# The Entra access token is the password; it is passed in the environment, not on the command line.
export MYSQL_PWD="$(az account get-access-token --resource-type oss-rdbms --query accessToken -o tsv)"
sql() { mysql -h "$FQDN" -u "$ADMIN" --enable-cleartext-plugin --ssl-mode=REQUIRED --batch --skip-column-names -e "$1"; }

if [[ "$(sql "SELECT COUNT(*) FROM mysql.user WHERE user = '$DB_USER'")" == 0 ]]; then
  sql "SET aad_auth_validate_oids_in_tenant = OFF; CREATE AADUSER '$DB_USER' IDENTIFIED BY '$CLIENT_ID';"
fi
sql "GRANT ALL PRIVILEGES ON \`$DB\`.* TO '$DB_USER'@'%';"
echo "Database user '$DB_USER' is ready."
