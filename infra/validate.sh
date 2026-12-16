#!/usr/bin/env bash
#
# Validates the Bicep templates.
#
#   ./validate.sh                    Offline, no Azure account needed: format, linter, compiler and snapshot tests
#   ./validate.sh --update           Accept the current output of the templates as new snapshots
#   ./validate.sh <resource-group>   Additionally lets Azure check the deployment and shows what it would change.
#                                    Uses the variables of main.bicepparam, changes nothing
#
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"

# the second one is installed by: az bicep install
bicep="$(command -v bicep || echo "$HOME/.azure/bin/bicep")"
if [[ ! -x "$bicep" ]]; then
  echo "Bicep is not installed: https://aka.ms/bicep-install" >&2
  exit 1
fi

failed=0
fail() {
  echo "FAILED: $*" >&2
  failed=1
}

# the compiler includes the linter and only prints warnings, here they are errors
compile() {
  local output
  if ! output="$("$bicep" "$@" --stdout 2>&1 >/dev/null)" || grep -qE ' : (Warning|Error) ' <<<"$output"; then
    echo "$output" >&2
    fail "$2"
  fi
}

echo "Format"
for file in main.bicep main.bicepparam modules/*.bicep tests/*.bicepparam; do
  if ! diff -u "$file" <("$bicep" format "$file" --stdout) >&2; then
    fail "$file is not formatted, run: bicep format $file"
  fi
done

echo "Compiler and linter"
compile build main.bicep
DATABASE_ADMIN_OBJECT_ID="${DATABASE_ADMIN_OBJECT_ID:-11111111-1111-1111-1111-111111111111}" \
  DATABASE_ADMIN_NAME="${DATABASE_ADMIN_NAME:-test}" compile build-params main.bicepparam

# A snapshot lists the resources with all values that are known before the deployment
echo "Snapshots"
mode=validate
if [[ "${1:-}" == --update ]]; then
  mode=overwrite
  shift
fi
for file in tests/*.bicepparam; do
  if [[ "$mode" == validate && ! -f "${file%.bicepparam}.snapshot.json" ]]; then
    fail "$file has no snapshot, run: ./validate.sh --update"
  elif ! "$bicep" snapshot "$file" --mode "$mode" --resource-group test --location westeurope \
    --subscription-id 00000000-0000-0000-0000-000000000000 --tenant-id 00000000-0000-0000-0000-000000000000; then
    fail "$file differs from its snapshot. If the change is intended, run: ./validate.sh --update"
  fi
done

if (( failed )); then
  exit 1
fi
echo "Templates are valid."

if [[ -n "${1:-}" ]]; then
  echo "Checking the deployment to the resource group $1"
  az deployment group validate --resource-group "$1" --parameters main.bicepparam --output none
  az deployment group what-if --resource-group "$1" --parameters main.bicepparam
fi
