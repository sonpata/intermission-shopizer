// Azure Database for MySQL Flexible Server, Microsoft Entra ID authentication only
// (passwordless). Password authentication is disabled. Access is private, through the
// delegated subnet from network.bicep.
//
// The Entra administrator can create database users. The application's managed identity is
// created as a user afterwards with infra/db/create-entra-app-user.sql (Bicep cannot do this).

@description('Azure region')
param location string

@description('Globally unique server name')
param serverName string

@description('Application database name, used as db.schema in the app')
param databaseName string

@description('Delegated subnet ID (Microsoft.DBforMySQL/flexibleServers)')
param subnetId string

@description('Private DNS zone ID linked to the VNet')
param privateDnsZoneId string

@description('Entra object ID of the administrator group or user')
param adminObjectId string

@description('Principal name (group display name or UPN) of the Entra administrator')
param adminPrincipalName string

@description('Entra tenant ID')
param tenantId string

@description('User-assigned identity the server uses for Microsoft Entra lookups (administrator validation)')
param entraLookupIdentityId string

@description('Local administrator login name. Required by the API but unusable: password auth is disabled')
param administratorLogin string = 'shopizeradmin'

param tags object = {}

resource server 'Microsoft.DBforMySQL/flexibleServers@2023-12-30' = {
  name: serverName
  location: location
  tags: tags
  sku: {
    name: 'Standard_B1ms'
    tier: 'Burstable'
  }
  identity: {
    type: 'UserAssigned'
    userAssignedIdentities: {
      '${entraLookupIdentityId}': {}
    }
  }
  properties: {
    version: '8.0.21'
    administratorLogin: administratorLogin
    authConfig: {
      activeDirectoryAuth: 'Enabled'
      passwordAuth: 'Disabled'
    }
    storage: {
      storageSizeGB: 20
      autoGrow: 'Enabled'
    }
    backup: {
      backupRetentionDays: 7
      geoRedundantBackup: 'Disabled'
    }
    highAvailability: {
      mode: 'Disabled'
    }
    network: {
      delegatedSubnetResourceId: subnetId
      privateDnsZoneResourceId: privateDnsZoneId
    }
  }
}

resource entraAdmin 'Microsoft.DBforMySQL/flexibleServers/administrators@2023-12-30' = {
  parent: server
  name: 'ActiveDirectory'
  properties: {
    administratorType: 'ActiveDirectory'
    login: adminPrincipalName
    sid: adminObjectId
    tenantId: tenantId
    identityResourceId: entraLookupIdentityId
  }
}

resource database 'Microsoft.DBforMySQL/flexibleServers/databases@2023-12-30' = {
  parent: server
  name: databaseName
  properties: {
    charset: 'utf8mb4'
    collation: 'utf8mb4_unicode_ci'
  }
}

output serverName string = server.name
output fqdn string = server.properties.fullyQualifiedDomainName
