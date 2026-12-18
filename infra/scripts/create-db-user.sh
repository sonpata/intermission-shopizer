#!/bin/bash
# Creates the passwordless MySQL user of the application and grants it access to its own schema.
# Runs in the Container Apps job defined in modules/database-user-job.bicep, as the Entra
# administrator of the server. Safe to run again, e.g. after the app identity was recreated.
set -euo pipefail

: "${MYSQL_HOST:?}" "${MYSQL_DATABASE:?}" "${ADMIN_USER:?}" "${ADMIN_CLIENT_ID:?}"
: "${APP_USER:?}" "${APP_CLIENT_ID:?}" "${IDENTITY_ENDPOINT:?}" "${IDENTITY_HEADER:?}"
CA_FILE="${MYSQL_SSL_CA:-/etc/pki/tls/certs/ca-bundle.crt}"

# The values end up in SQL statements
for value in "$MYSQL_DATABASE" "$APP_USER" "$APP_CLIENT_ID"; do
  [[ "$value" =~ ^[A-Za-z0-9_-]+$ ]] || { echo "Invalid value: $value" >&2; exit 1; }
done

# Entra token of the managed identity. The mysql image has no guaranteed HTTP client, use bash.
get_token() {
  local url="${IDENTITY_ENDPOINT#http://}" address path host port response
  address="${url%%/*}"
  path="/${url#*/}"
  host="${address%%:*}"
  port="${address##*:}"
  [[ "$port" == "$address" ]] && port=80

  exec 3<>"/dev/tcp/$host/$port"
  printf 'GET %s?api-version=2019-08-01&resource=https%%3A%%2F%%2Fossrdbms-aad.database.windows.net&client_id=%s HTTP/1.0\r\nHost: %s\r\nX-IDENTITY-HEADER: %s\r\nConnection: close\r\n\r\n' \
    "$path" "$ADMIN_CLIENT_ID" "$address" "$IDENTITY_HEADER" >&3
  response="$(cat <&3)"
  exec 3>&-
  sed -n 's/.*"access_token" *: *"\([^"]*\)".*/\1/p' <<<"$response"
}

token="$(get_token)"
[[ -n "$token" ]] || { echo "Managed identity endpoint returned no token" >&2; exit 1; }

# Validating the client id in the tenant would require Microsoft Graph permissions for the server
MYSQL_PWD="$token" mysql --host="$MYSQL_HOST" --user="$ADMIN_USER" --enable-cleartext-plugin \
  --ssl-mode=VERIFY_IDENTITY --ssl-ca="$CA_FILE" --connect-timeout=30 <<SQL
SET aad_auth_validate_oids_in_tenant = OFF;
DROP USER IF EXISTS '$APP_USER'@'%';
CREATE AADUSER '$APP_USER' IDENTIFIED BY '$APP_CLIENT_ID';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES ON \`$MYSQL_DATABASE\`.* TO '$APP_USER'@'%';
SQL

echo "Created user $APP_USER with access to $MYSQL_DATABASE"
