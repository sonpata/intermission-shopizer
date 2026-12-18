#!/usr/bin/env bash
# Validates the Bicep templates.
#   ./infra/validate.sh                         offline: lint, compile, security rules
#   ./infra/validate.sh --azure <rg> [dev|prod] also validate against Azure and show the changes
#                                               (az login required, deploys nothing)
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"

usage() { echo "Usage: $0 [--azure <resource group> [dev|prod]]" >&2; exit 2; }
[[ $# -eq 0 || ( "$1" == --azure && $# -ge 2 && $# -le 3 ) ]] || usage

command -v jq >/dev/null || { echo "jq is required" >&2; exit 1; }
if command -v bicep >/dev/null; then
  bicep() { command bicep "$@"; }
elif command -v az >/dev/null; then
  # az bicep takes the file as an option
  bicep() { local command="$1" file="$2"; shift 2; az bicep "$command" --file "$file" "$@"; }
else
  echo "Bicep CLI or Azure CLI is required: https://aka.ms/bicep-install" >&2
  exit 1
fi

out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT

# Compiling the parameter files needs values. Placeholders are only good for offline checks.
if [[ $# -eq 0 ]]; then
  export SHOPIZER_JWT_SECRET="offline-validation-placeholder-00"
  export SHOPIZER_SECRET_KEY="offline-validation-placeholder-0"
  export SHOPIZER_IMAGE="example.azurecr.io/shopizer:validation"
fi

echo "== Shell scripts"
bash -n scripts/create-db-user.sh

echo "== Lint"
# Bicep only warns about misspelled properties or wrong types, treat that as a failure as well
lint="$(bicep lint main.bicep 2>&1)" || { echo "$lint" >&2; exit 1; }
if grep -q ' : Warning ' <<<"$lint"; then
  echo "$lint" >&2
  exit 1
fi

echo "== Compile"
bicep build main.bicep --outfile "$out/main.json"
for parameters in parameters/*.bicepparam; do
  echo "$parameters"
  bicep build-params "$parameters" --outfile "$out/$(basename "$parameters").json"
done

echo "== Security rules"
violations="$(jq -r -f scripts/assert-template.jq "$out/main.json")"
if [[ -n "$violations" ]]; then
  echo "$violations" >&2
  exit 1
fi

if [[ $# -gt 0 ]]; then
  echo "== Azure validation"
  args=(--resource-group "$2" --parameters "parameters/${3:-dev}.bicepparam")
  az deployment group validate "${args[@]}" --output none
  az deployment group what-if "${args[@]}"
fi

echo "Templates are valid"
