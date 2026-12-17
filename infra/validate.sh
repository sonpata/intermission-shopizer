#!/usr/bin/env bash
# Template validation.
#   ./infra/validate.sh                    offline: compile and lint (no Azure sign-in)
#   ./infra/validate.sh <resource-group>   also: Azure preflight validation and what-if
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"

bicep() { if command -v az >/dev/null; then az bicep "$1" --file "${@:2}"; else command bicep "$@"; fi; }

for file in main.bicep modules/*.bicep; do
  echo "lint  $file"
  bicep lint "$file"
done
echo "build main.bicep, main.bicepparam"
bicep build main.bicep --stdout >/dev/null
bicep build-params main.bicepparam --stdout >/dev/null

if [[ $# -ge 1 ]]; then
  for deploy_app in false true; do
    echo "validate (deployApp=$deploy_app)"
    DEPLOY_APP=$deploy_app az deployment group validate --resource-group "$1" --parameters main.bicepparam --output none
  done
  DEPLOY_APP=true az deployment group what-if --resource-group "$1" --parameters main.bicepparam
fi
echo "OK"
