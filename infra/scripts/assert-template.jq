# Security rules for the compiled ARM template. Outputs one line per violation.
def resources($type): [.. | objects | select(.type? == $type and has("apiVersion"))];
def check($ok; $message): if $ok then empty else $message end;

. as $template
| resources("Microsoft.DBforMySQL/flexibleServers") as $mysql
| resources("Microsoft.DBforMySQL/flexibleServers/configurations") as $config
| resources("Microsoft.App/containerApps") as $apps
| [$apps[], resources("Microsoft.App/jobs")[] | .properties.template.containers[].env[]] as $env
| check(($mysql | length) == 1; "expected exactly one MySQL server"),
  check(all($mysql[]; .properties.network.delegatedSubnetResourceId != null); "MySQL must be integrated in the virtual network"),
  check(resources("Microsoft.DBforMySQL/flexibleServers/administrators") | length == 1; "MySQL needs an Entra administrator"),
  check(any($config[]; (.name | contains("aad_auth_only")) and .properties.value == "ON"); "MySQL password authentication must be disabled"),
  check(any($config[]; (.name | contains("require_secure_transport")) and .properties.value == "ON"); "MySQL must require TLS"),
  check(resources("Microsoft.DBforMySQL/flexibleServers/firewallRules") | length == 0; "MySQL must not have firewall rules"),
  check(($apps | length) == 1; "expected exactly one container app"),
  check(all($env[]; (.name | test("PASSWORD|PWD"; "i")) | not); "containers must not receive a password"),
  check(all($env[]; (.name | test("SECRET|KEY"; "i") | not) or has("secretRef")); "secrets must be passed with secretRef"),
  check(all($apps[].properties.configuration.secrets[]; has("keyVaultUrl") and (has("value") | not)); "secrets must come from Key Vault"),
  check(all(resources("Microsoft.ContainerRegistry/registries")[]; .properties.adminUserEnabled == false); "registry admin user must be disabled"),
  check(all(resources("Microsoft.KeyVault/vaults")[]; .properties.enableRbacAuthorization); "Key Vault must use RBAC"),
  check(all(resources("Microsoft.Storage/storageAccounts")[]; .properties.allowSharedKeyAccess == false); "storage account keys must be disabled"),
  check([$template | .. | strings | select(test("listKeys|listCredentials"; "i"))] | length == 0; "templates must not read account keys")
