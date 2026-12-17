param name string
param location string
param tags object
param databaseName string
param skuName string
param skuTier string
param serverIdentityId string
param entraAdminLogin string
param entraAdminObjectId string
@secure()
param bootstrapPassword string
param privateEndpointSubnetId string
param vnetId string
param logAnalyticsId string

var authPlugin = 'com.azure.identity.extensions.jdbc.mysql.AzureMysqlAuthenticationPlugin'

resource server 'Microsoft.DBforMySQL/flexibleServers@2024-12-30' = {
  name: name
  location: location
  tags: tags
  sku: { name: skuName, tier: skuTier }
  identity: {
    type: 'UserAssigned'
    userAssignedIdentities: { '${serverIdentityId}': {} }
  }
  properties: {
    version: '8.4'
    administratorLogin: 'bootstrapadmin'
    administratorLoginPassword: bootstrapPassword
    storage: { storageSizeGB: 32, autoGrow: 'Enabled' }
    backup: { backupRetentionDays: 7, geoRedundantBackup: 'Disabled' }
    highAvailability: { mode: 'Disabled' }
    // Reachable through the private endpoint only.
    network: { publicNetworkAccess: 'Disabled' }
  }
}

resource database 'Microsoft.DBforMySQL/flexibleServers/databases@2024-12-30' = {
  parent: server
  name: databaseName
  properties: { charset: 'utf8mb4', collation: 'utf8mb4_0900_ai_ci' }
}

// The server accepts one change at a time, hence the dependsOn chain.
resource entraAdmin 'Microsoft.DBforMySQL/flexibleServers/administrators@2024-12-30' = {
  parent: server
  name: 'ActiveDirectory'
  properties: {
    administratorType: 'ActiveDirectory'
    identityResourceId: serverIdentityId
    login: entraAdminLogin
    sid: entraAdminObjectId
    tenantId: tenant().tenantId
  }
  dependsOn: [ database ]
}

resource entraOnly 'Microsoft.DBforMySQL/flexibleServers/configurations@2024-12-30' = {
  parent: server
  name: 'aad_auth_only'
  properties: { value: 'ON', source: 'user-override' }
  dependsOn: [ entraAdmin ]
}

module privateEndpoint 'private-endpoint.bicep' = {
  name: 'mysql-private-endpoint'
  params: {
    name: 'pe-${name}'
    location: location
    tags: tags
    subnetId: privateEndpointSubnetId
    vnetId: vnetId
    targetId: server.id
    groupId: 'mysqlServer'
    dnsZoneName: 'privatelink.mysql.database.azure.com'
  }
  dependsOn: [ entraOnly ]
}

// The newer versions offered by the linter are older and lack category groups.
#disable-next-line use-recent-api-versions
resource diagnostics 'Microsoft.Insights/diagnosticSettings@2021-05-01-preview' = {
  scope: server
  name: 'to-log-analytics'
  properties: {
    workspaceId: logAnalyticsId
    logs: [ { categoryGroup: 'allLogs', enabled: true } ]
    metrics: [ { category: 'AllMetrics', enabled: true } ]
  }
}

output name string = server.name
output fqdn string = server.properties.fullyQualifiedDomainName
// Contains no secret: the plugin fetches a token at connect time.
output jdbcUrl string = 'jdbc:mysql://${server.properties.fullyQualifiedDomainName}:3306/${databaseName}?sslMode=VERIFY_IDENTITY&serverTimezone=UTC&characterEncoding=UTF-8&defaultAuthenticationPlugin=${authPlugin}&authenticationPlugins=${authPlugin}'
