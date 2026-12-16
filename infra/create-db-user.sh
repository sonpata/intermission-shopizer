#!/usr/bin/env bash
#
# Creates the database user of the application. It has no password: the managed identity of the application signs in with
# a Microsoft Entra token. Can be repeated, the user is created again.
#
#   ./create-db-user.sh <host> <database> <user> <client id of the managed identity>
#
# Run it as the database administrator (az login), from the address in ADMIN_IP_ADDRESS. Needs the MySQL client, the
# client of MariaDB does not work.
#
set -euo pipefail

if (( $# != 4 )); then
  echo "Usage: $0 <host> <database> <user> <client id>" >&2
  exit 1
fi
host="$1" database="$2" user="$3" client_id="$4"

if [[ ! "$database" =~ ^[A-Za-z0-9]+$ || ! "$user" =~ ^[A-Za-z0-9-]{1,32}$ || ! "$client_id" =~ ^[0-9a-fA-F-]{36}$ ]]; then
  echo "Invalid name of the database or user, or invalid client id." >&2
  exit 1
fi
if ! mysql --help 2>/dev/null | grep -q -- --ssl-mode; then
  echo "The MySQL client is required: https://dev.mysql.com/downloads/mysql/" >&2
  exit 1
fi

# The token is only sent to a server with a trusted certificate
certificates="${SSL_CA_FILE:-/etc/ssl/certs/ca-certificates.crt}"
if [[ ! -f "$certificates" ]]; then
  echo "$certificates does not exist, set SSL_CA_FILE to a file with trusted root certificates." >&2
  exit 1
fi

admin="${DATABASE_ADMIN_NAME:-$(az ad signed-in-user show --query userPrincipalName --output tsv)}"
MYSQL_PWD="$(az account get-access-token --resource-type oss-rdbms --query accessToken --output tsv)"
export MYSQL_PWD

# The client id is passed directly, so it does not have to be looked up in the directory
mysql --host="$host" --user="$admin" --enable-cleartext-plugin --ssl-mode=VERIFY_IDENTITY --ssl-ca="$certificates" <<EOF
SET aad_auth_validate_oids_in_tenant = OFF;
DROP USER IF EXISTS '$user'@'%';
CREATE AADUSER '$user' IDENTIFIED BY '$client_id';
GRANT ALL PRIVILEGES ON \`$database\`.* TO '$user'@'%';
EOF
echo "Created the database user $user."
