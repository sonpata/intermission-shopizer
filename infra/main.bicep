// Shopizer on Azure: App Service (container) + Azure Database for MySQL (Entra ID, passwordless)
// + Blob Storage (CMS) + Azure Communication Services (Email) + user-assigned managed identity.
//
// Deploy into an existing resource group:
//   az deployment group what-if -g <rg> -f infra/main.bicep -p infra/main.bicepparam
//   az deployment group create  -g <rg> -f infra/main.bicep -p infra/main.bicepparam
//
// After the first deployment, run infra/db/create-entra-app-user.sql once as the Entra admin.

targetScope = 'resourceGroup'

@description('Prefix for resource names: lowercase letters and digits only, 3 to 10 characters')
@minLength(3)
@maxLength(10)
param namePrefix string

@description('Azure region for regional resources')
param location string = resourceGroup().location

@description('ACS data location. Communication resources are not regional')
param acsDataLocation string = 'United States'

@description('Container image of the shop')
param appImage string = 'shopizerecomm/shopizer:3.2.7'

@description('Entra object ID of the group (recommended) or user that becomes the MySQL Entra administrator')
param mysqlAdminObjectId string

@description('Principal name of the MySQL Entra administrator (group display name or UPN)')
param mysqlAdminPrincipalName string

@description('Entra tenant ID')
param tenantId string = tenant().tenantId

@secure()
@minLength(16)
@description('Shopizer secretKey, at least 16 characters (SHOPIZER_SECRET_KEY)')
param shopizerSecretKey string

@secure()
@minLength(32)
@description('JWT signing secret, at least 32 characters (JWT_SECRET)')
param jwtSecret string

param tags object = {
  application: 'shopizer'
}

// Globally unique suffix for names that must be unique across Azure (MySQL, App Service)
var uniq = uniqueString(resourceGroup().id)

resource appIdentity 'Microsoft.ManagedIdentity/userAssignedIdentities@2023-01-31' = {
  name: '${namePrefix}-app-id'
  location: location
  tags: tags
}

module network 'modules/network.bicep' = {
  name: 'network'
  params: {
    location: location
    namePrefix: namePrefix
    tags: tags
  }
}

// Identity the MySQL server uses for Entra lookups. Separate from the app identity.
// It needs Microsoft Graph directory-read permissions granted once after deployment (see infra/README.md).
resource mysqlEntraIdentity 'Microsoft.ManagedIdentity/userAssignedIdentities@2023-01-31' = {
  name: '${namePrefix}-mysql-entra-id'
  location: location
  tags: tags
}

module mysql 'modules/mysql.bicep' = {
  name: 'mysql'
  params: {
    location: location
    serverName: '${namePrefix}-mysql-${uniq}'
    databaseName: 'SALESMANAGER'
    subnetId: network.outputs.mysqlSubnetId
    privateDnsZoneId: network.outputs.privateDnsZoneId
    adminObjectId: mysqlAdminObjectId
    adminPrincipalName: mysqlAdminPrincipalName
    tenantId: tenantId
    entraLookupIdentityId: mysqlEntraIdentity.id
    tags: tags
  }
  dependsOn: [
    network
  ]
}

module storage 'modules/storage.bicep' = {
  name: 'storage'
  params: {
    location: location
    namePrefix: namePrefix
    tags: tags
  }
}

module communication 'modules/communication.bicep' = {
  name: 'communication'
  params: {
    namePrefix: namePrefix
    dataLocation: acsDataLocation
    tags: tags
  }
}

// Connection strings are built here from listKeys(), stored in Key Vault, and never written to
// outputs or app settings.
resource storageAccount 'Microsoft.Storage/storageAccounts@2023-05-01' existing = {
  name: storage.outputs.accountName
}

resource acs 'Microsoft.Communication/communicationServices@2023-04-01' existing = {
  name: communication.outputs.communicationServiceName
}

// Secrets go into Key Vault. The app reads them back through Key Vault references.
module keyVault 'modules/keyvault.bicep' = {
  name: 'keyvault'
  params: {
    location: location
    namePrefix: namePrefix
    appPrincipalId: appIdentity.properties.principalId
    blobConnectionString: 'DefaultEndpointsProtocol=https;AccountName=${storageAccount.name};AccountKey=${storageAccount.listKeys().keys[0].value};EndpointSuffix=${environment().suffixes.storage}'
    acsConnectionString: acs.listKeys().primaryConnectionString
    shopizerSecretKey: shopizerSecretKey
    jwtSecret: jwtSecret
    tags: tags
  }
}

module app 'modules/app.bicep' = {
  name: 'app'
  params: {
    location: location
    appName: '${namePrefix}-shop-${uniq}'
    planName: '${namePrefix}-plan'
    appImage: appImage
    appSubnetId: network.outputs.appSubnetId
    identityId: appIdentity.id
    identityClientId: appIdentity.properties.clientId
    dbUser: appIdentity.name
    dbHost: mysql.outputs.fqdn
    blobSecretUri: keyVault.outputs.blobSecretUri
    acsSecretUri: keyVault.outputs.acsSecretUri
    shopizerSecretUri: keyVault.outputs.shopizerSecretUri
    jwtSecretUri: keyVault.outputs.jwtSecretUri
    tags: tags
  }
}

output appIdentityName string = appIdentity.name
output mysqlServerFqdn string = mysql.outputs.fqdn
output appHostName string = app.outputs.defaultHostName
output keyVaultName string = keyVault.outputs.vaultName
output mysqlEntraLookupIdentityName string = mysqlEntraIdentity.name
