metadata description = 'Azure Database for MySQL, sign in only with Microsoft Entra.'

param location string
param serverName string
param identityName string
param adminObjectId string
param adminName string
param adminIpAddress string
param sku { name: string, tier: string }
param highAvailability bool
param privateEndpointSubnetId string
param privateDnsZoneId string

@description('Azure requires an administrator with a password to create a server. The password is random, not stored anywhere, and useless because of aad_auth_only.')
@secure()
param unusedPassword string = newGuid()

// The server uses it to look up Entra users in Microsoft Graph
resource identity 'Microsoft.ManagedIdentity/userAssignedIdentities@2024-11-30' = {
  name: identityName
  location: location
}

resource server 'Microsoft.DBforMySQL/flexibleServers@2024-12-30' = {
  name: serverName
  location: location
  sku: sku
  identity: {
    type: 'UserAssigned'
    userAssignedIdentities: {
      '${identity.id}': {}
    }
  }
  properties: {
    createMode: 'Default'
    version: '8.4'
    administratorLogin: 'unused'
    administratorLoginPassword: 'A!${unusedPassword}'
    storage: {
      storageSizeGB: 32
      autoGrow: 'Enabled'
    }
    backup: {
      backupRetentionDays: 14
      geoRedundantBackup: 'Disabled'
    }
    highAvailability: {
      mode: highAvailability ? 'ZoneRedundant' : 'Disabled'
    }
    network: {
      publicNetworkAccess: empty(adminIpAddress) ? 'Disabled' : 'Enabled'
    }
  }
}

// The server accepts one change at a time, hence the dependsOn below

resource administrator 'Microsoft.DBforMySQL/flexibleServers/administrators@2024-12-30' = {
  parent: server
  name: 'ActiveDirectory'
  properties: {
    administratorType: 'ActiveDirectory'
    identityResourceId: identity.id
    login: adminName
    sid: adminObjectId
    tenantId: tenant().tenantId
  }
}

resource entraOnly 'Microsoft.DBforMySQL/flexibleServers/configurations@2024-12-30' = {
  parent: server
  name: 'aad_auth_only'
  properties: {
    value: 'ON'
    source: 'user-override'
  }
  dependsOn: [administrator]
}

resource requireTls 'Microsoft.DBforMySQL/flexibleServers/configurations@2024-12-30' = {
  parent: server
  name: 'require_secure_transport'
  properties: {
    value: 'ON'
    source: 'user-override'
  }
  dependsOn: [entraOnly]
}

// Lower case, because the server does not distinguish upper and lower case names (lower_case_table_names=1)
resource database 'Microsoft.DBforMySQL/flexibleServers/databases@2024-12-30' = {
  parent: server
  name: 'salesmanager'
  properties: {
    charset: 'utf8mb4'
    collation: 'utf8mb4_0900_ai_ci'
  }
  dependsOn: [requireTls]
}

resource adminAccess 'Microsoft.DBforMySQL/flexibleServers/firewallRules@2024-12-30' = if (!empty(adminIpAddress)) {
  parent: server
  name: 'admin'
  properties: {
    startIpAddress: adminIpAddress
    endIpAddress: adminIpAddress
  }
  dependsOn: [database]
}

resource privateEndpoint 'Microsoft.Network/privateEndpoints@2026-01-01' = {
  name: 'pe-${serverName}'
  location: location
  properties: {
    subnet: {
      id: privateEndpointSubnetId
    }
    privateLinkServiceConnections: [
      {
        name: 'mysql'
        properties: {
          privateLinkServiceId: server.id
          groupIds: ['mysqlServer']
        }
      }
    ]
  }
  dependsOn: [database, adminAccess]

  resource dns 'privateDnsZoneGroups' = {
    name: 'default'
    properties: {
      privateDnsZoneConfigs: [
        {
          name: 'mysql'
          properties: {
            privateDnsZoneId: privateDnsZoneId
          }
        }
      ]
    }
  }
}

output hostName string = server.properties.fullyQualifiedDomainName
output databaseName string = database.name
output identityPrincipalId string = identity.properties.principalId
