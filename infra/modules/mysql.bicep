param name string
param location string
param tags object
param version string
param skuName string
param skuTier string
param storageSizeGB int
param backupRetentionDays int
param highAvailability bool
param subnetId string
param privateDnsZoneId string

@description('User-assigned identity the server uses for Entra authentication.')
param serverIdentityId string

@description('Name of the Entra administrator, also its MySQL user name.')
@maxLength(32)
param entraAdminName string

@description('Client id of the managed identity used as Entra administrator.')
param entraAdminClientId string

@secure()
param unusedAdminPassword string

param databaseName string
param logAnalyticsWorkspaceId string

resource server 'Microsoft.DBforMySQL/flexibleServers@2023-12-30' = {
  name: name
  location: location
  tags: tags
  sku: {
    name: skuName
    tier: skuTier
  }
  identity: {
    type: 'UserAssigned'
    userAssignedIdentities: {
      '${serverIdentityId}': {}
    }
  }
  properties: {
    createMode: 'Default'
    version: version
    administratorLogin: 'disabledadmin'
    administratorLoginPassword: 'Aa1!${unusedAdminPassword}'
    storage: {
      storageSizeGB: storageSizeGB
      autoGrow: 'Enabled'
    }
    backup: {
      backupRetentionDays: backupRetentionDays
      geoRedundantBackup: 'Disabled'
    }
    highAvailability: {
      mode: highAvailability ? 'ZoneRedundant' : 'Disabled'
    }
    // VNet integration, the server has no public endpoint
    network: {
      delegatedSubnetResourceId: subnetId
      privateDnsZoneResourceId: privateDnsZoneId
    }
  }
}

// The server accepts one management operation at a time, hence the dependsOn chain

resource entraAdmin 'Microsoft.DBforMySQL/flexibleServers/administrators@2023-12-30' = {
  parent: server
  name: 'ActiveDirectory'
  properties: {
    administratorType: 'ActiveDirectory'
    identityResourceId: serverIdentityId
    login: entraAdminName
    // For managed identities MySQL expects the client id here, not the object id
    sid: entraAdminClientId
    tenantId: tenant().tenantId
  }
}

resource database 'Microsoft.DBforMySQL/flexibleServers/databases@2023-12-30' = {
  parent: server
  name: databaseName
  properties: {
    charset: 'utf8mb4'
    collation: 'utf8mb4_0900_ai_ci'
  }
  dependsOn: [
    entraAdmin
  ]
}

resource entraOnly 'Microsoft.DBforMySQL/flexibleServers/configurations@2023-12-30' = {
  parent: server
  name: 'aad_auth_only'
  properties: {
    value: 'ON'
    source: 'user-override'
  }
  dependsOn: [
    database
  ]
}

resource requireTls 'Microsoft.DBforMySQL/flexibleServers/configurations@2023-12-30' = {
  parent: server
  name: 'require_secure_transport'
  properties: {
    value: 'ON'
    source: 'user-override'
  }
  dependsOn: [
    entraOnly
  ]
}

resource slowQueryLog 'Microsoft.DBforMySQL/flexibleServers/configurations@2023-12-30' = {
  parent: server
  name: 'slow_query_log'
  properties: {
    value: 'ON'
    source: 'user-override'
  }
  dependsOn: [
    requireTls
  ]
}

resource diagnostics 'Microsoft.Insights/diagnosticSettings@2021-05-01-preview' = {
  name: 'log-analytics'
  scope: server
  properties: {
    workspaceId: logAnalyticsWorkspaceId
    logs: [
      {
        category: 'MySqlSlowLogs'
        enabled: true
      }
    ]
    metrics: [
      {
        category: 'AllMetrics'
        enabled: true
      }
    ]
  }
  dependsOn: [
    slowQueryLog
  ]
}

output host string = server.properties.fullyQualifiedDomainName
