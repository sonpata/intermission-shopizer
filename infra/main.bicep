// All Azure resources for Shopizer. Scope: one resource group.
targetScope = 'resourceGroup'

@description('Prefix for resource names.')
@minLength(3)
@maxLength(12)
param namePrefix string = 'shopizer'

@description('Azure region.')
param location string = resourceGroup().location

@description('Sign-in name (UPN or group name) of the Microsoft Entra administrator of MySQL.')
param mysqlEntraAdminLogin string

@description('Object ID of that user or group.')
param mysqlEntraAdminObjectId string

@description('Required by Azure to create the server. Password sign-in is disabled (aad_auth_only), so it is never used or stored.')
@secure()
param mysqlBootstrapPassword string = 'Aa1-${newGuid()}'

param mysqlSkuName string = 'Standard_B1ms'

@allowed([ 'Burstable', 'GeneralPurpose', 'MemoryOptimized' ])
param mysqlSkuTier string = 'Burstable'

@description('false on the first run: the image must be in the registry and the database user must exist before the app can start.')
param deployApp bool = false

@description('Container image tag in the registry.')
param imageTag string = 'latest'

@description('Expose the app to the internet. Read the security notes in infra/README.md first.')
param externalIngress bool = false

var suffix = uniqueString(resourceGroup().id)
var databaseName = 'SALESMANAGER'
var databaseUser = 'shopizer-app'
var tags = { application: 'shopizer' }

module monitoring 'modules/monitoring.bicep' = {
  name: 'monitoring'
  params: { name: 'log-${namePrefix}-${suffix}', location: location, tags: tags }
}

module network 'modules/network.bicep' = {
  name: 'network'
  params: { name: 'vnet-${namePrefix}', location: location, tags: tags }
}

module identity 'modules/identity.bicep' = {
  name: 'identity'
  params: { namePrefix: namePrefix, location: location, tags: tags }
}

module registry 'modules/registry.bicep' = {
  name: 'registry'
  params: {
    name: 'acr${suffix}'
    location: location
    tags: tags
    pullPrincipalId: identity.outputs.appPrincipalId
  }
}

module mysql 'modules/mysql.bicep' = {
  name: 'mysql'
  params: {
    name: 'mysql-${namePrefix}-${suffix}'
    location: location
    tags: tags
    databaseName: databaseName
    skuName: mysqlSkuName
    skuTier: mysqlSkuTier
    serverIdentityId: identity.outputs.mysqlIdentityId
    entraAdminLogin: mysqlEntraAdminLogin
    entraAdminObjectId: mysqlEntraAdminObjectId
    bootstrapPassword: mysqlBootstrapPassword
    privateEndpointSubnetId: network.outputs.privateEndpointSubnetId
    vnetId: network.outputs.vnetId
    logAnalyticsId: monitoring.outputs.workspaceId
  }
}

module storage 'modules/storage.bicep' = {
  name: 'storage'
  params: {
    name: 'st${suffix}'
    location: location
    tags: tags
    privateEndpointSubnetId: network.outputs.privateEndpointSubnetId
    vnetId: network.outputs.vnetId
  }
}

module environment 'modules/container-env.bicep' = {
  name: 'container-env'
  params: {
    name: 'cae-${namePrefix}'
    location: location
    tags: tags
    subnetId: network.outputs.appSubnetId
    logAnalyticsId: monitoring.outputs.workspaceId
    storageAccountName: storage.outputs.accountName
    shareName: storage.outputs.shareName
  }
}

module app 'modules/container-app.bicep' = if (deployApp) {
  name: 'container-app'
  params: {
    name: 'ca-${namePrefix}'
    location: location
    tags: tags
    environmentId: environment.outputs.environmentId
    environmentDomain: environment.outputs.defaultDomain
    storageName: environment.outputs.storageName
    identityId: identity.outputs.appIdentityId
    identityClientId: identity.outputs.appClientId
    registryServer: registry.outputs.loginServer
    image: '${registry.outputs.loginServer}/shopizer:${imageTag}'
    jdbcUrl: mysql.outputs.jdbcUrl
    databaseUser: databaseUser
    externalIngress: externalIngress
  }
}

output registryName string = registry.outputs.name
output mysqlServerName string = mysql.outputs.name
output mysqlFqdn string = mysql.outputs.fqdn
output databaseName string = databaseName
output databaseUser string = databaseUser
output appIdentityClientId string = identity.outputs.appClientId
output appUrl string = deployApp ? app!.outputs.url : ''
