#!/usr/bin/env bash
#
# Deploys Shopizer with all Azure resources. Can be repeated, for example for a new version of the application.
#
#   ADMIN_IP_ADDRESS=<your public IPv4 address> ./deploy.sh <resource-group> <image-tag>
#
# Before: az login, create the resource group, build the application (./backend install). See README.md.
# The database is reachable from ADMIN_IP_ADDRESS only while this script runs.
#
set -Eeuo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"

if (( $# != 2 )) || [[ -z "${ADMIN_IP_ADDRESS:-}" ]]; then
  echo "Usage: ADMIN_IP_ADDRESS=<your public IPv4 address> $0 <resource-group> <image-tag>" >&2
  exit 1
fi
group="$1" tag="$2"
jar=../sm-shop/target/shopizer.jar
if [[ ! -f "$jar" ]]; then
  echo "$jar does not exist, run: ./backend install" >&2
  exit 1
fi
az group show --name "$group" --output none

# a group can be the administrator: set both variables
if [[ -z "${DATABASE_ADMIN_OBJECT_ID:-}" || -z "${DATABASE_ADMIN_NAME:-}" ]]; then
  DATABASE_ADMIN_OBJECT_ID="$(az ad signed-in-user show --query id --output tsv)"
  DATABASE_ADMIN_NAME="$(az ad signed-in-user show --query userPrincipalName --output tsv)"
fi
export ADMIN_IP_ADDRESS DATABASE_ADMIN_OBJECT_ID DATABASE_ADMIN_NAME

deploy() {
  az deployment group create --resource-group "$group" --name "$1" --parameters main.bicepparam --output none
}
output() {
  az deployment group show --resource-group "$group" --name "$1" --query "properties.outputs.$2.value" --output tsv
}

# Creates the secrets that are not in the Key Vault yet. Existing ones must never change, see README.md.
vault_id="$(az keyvault list --resource-group "$group" --query "[0].id" --output tsv)"
existing=''
if [[ -n "$vault_id" ]]; then
  existing="$(az rest --method get --url "$vault_id/secrets?api-version=2025-05-01" --query "value[].name" --output tsv)"
fi
new_secret() {
  local variable="$1" name="$2" value="$3"
  if grep -qx "$name" <<<"$existing"; then
    unset "$variable"
  else
    export "$variable=${!variable:-$value}"
  fi
}
new_secret SHOPIZER_SECRET_KEY shopizer-secret-key "$(openssl rand -base64 32)"
new_secret JWT_SECRET jwt-secret "$(openssl rand -base64 64 | tr -d '\n')"
new_secret SHOPIZER_ADMIN_PASSWORD shopizer-admin-password "$(openssl rand -base64 18)"

trap 'echo "Failed. The database may still be reachable from $ADMIN_IP_ADDRESS, run this script again." >&2' ERR

echo "1/4 Resources"
CONTAINER_IMAGE='' deploy shopizer-resources
unset SHOPIZER_SECRET_KEY JWT_SECRET SHOPIZER_ADMIN_PASSWORD

echo "2/4 Database user"
./create-db-user.sh "$(output shopizer-resources databaseHost)" "$(output shopizer-resources databaseName)" \
  "$(output shopizer-resources appIdentityName)" "$(output shopizer-resources appIdentityClientId)"

echo "3/4 Image"
az acr build --registry "$(output shopizer-resources registryName)" --image "shopizer:$tag" ../sm-shop

echo "4/4 Application, and closing the access to the database"
CONTAINER_IMAGE="$(output shopizer-resources registryServer)/shopizer:$tag"
ADMIN_IP_ADDRESS=''
export CONTAINER_IMAGE
deploy shopizer-application

echo "Shopizer: $(output shopizer-application appUrl)"
echo "Sender address for email: $(output shopizer-application emailSenderAddress)"
echo "The password of admin@shopizer.com is in the Key Vault $(output shopizer-application keyVaultName): shopizer-admin-password"
