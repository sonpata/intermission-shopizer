#!/usr/bin/env bash
# Usage: infra/scripts/deploy.sh <resource-group>
# Needs: az (signed in), mysql client, and a jar built with ./mvnw clean install.
# Run as the MySQL Entra administrator. Set EXTERNAL_INGRESS=true to publish the app.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
RG="${1:?usage: deploy.sh <resource-group>}"
[[ -f "$ROOT/sm-shop/target/shopizer.jar" ]] || { echo "Build first: ./mvnw clean install" >&2; exit 1; }

export MYSQL_ADMIN_LOGIN="${MYSQL_ADMIN_LOGIN:-$(az ad signed-in-user show --query userPrincipalName -o tsv)}"
export MYSQL_ADMIN_OBJECT_ID="${MYSQL_ADMIN_OBJECT_ID:-$(az ad signed-in-user show --query id -o tsv)}"
export IMAGE_TAG="${IMAGE_TAG:-$(git -C "$ROOT" rev-parse --short HEAD)}"

deploy() {
  DEPLOY_APP=$1 az deployment group create --resource-group "$RG" --name shopizer \
    --parameters "$ROOT/infra/main.bicepparam" --output none
}
output() { az deployment group show -g "$RG" -n shopizer --query "properties.outputs.$1.value" -o tsv; }

echo "1/4 infrastructure"; deploy false
echo "2/4 image";          az acr build --registry "$(output registryName)" --image "shopizer:$IMAGE_TAG" --file "$ROOT/sm-shop/Dockerfile.azure" "$ROOT/sm-shop"
echo "3/4 database user";  "$ROOT/infra/scripts/create-db-user.sh" "$RG"
echo "4/4 application";    deploy true
echo "Deployed: $(output appUrl)"
