metadata description = 'Shopizer backend on Azure Container Apps with passwordless Azure Database for MySQL.'

targetScope = 'resourceGroup'

@description('Environment name, part of all resource names.')
@minLength(2)
@maxLength(6)
param environmentName string

@description('Azure region.')
param location string = resourceGroup().location

@description('Tags for all resources.')
param tags object = {}

@description('Image with tag, e.g. <registry>.azurecr.io/shopizer:3.2.7. Leave empty for the first deployment: the registry and the database user have to exist before the application can start.')
param containerImage string = ''

@description('CIDR ranges allowed to call the application. Empty allows everyone.')
param allowedIpRanges string[] = []

@description('MySQL version.')
@allowed(['8.0.21', '8.4'])
param mysqlVersion string = '8.4'

@description('MySQL compute size, e.g. Standard_B2s or Standard_D2ds_v4.')
param mysqlSkuName string = 'Standard_B2s'

@description('MySQL compute tier matching mysqlSkuName.')
@allowed(['Burstable', 'GeneralPurpose', 'MemoryOptimized'])
param mysqlSkuTier string = 'Burstable'

@description('MySQL storage in GiB, grows automatically.')
@minValue(20)
param mysqlStorageSizeGB int = 20

@description('Days to keep MySQL backups.')
@minValue(1)
@maxValue(35)
param mysqlBackupRetentionDays int = 7

@description('Zone redundant standby server. Not available in the Burstable tier.')
param mysqlHighAvailability bool = false

@description('Key used to sign the JWT login tokens.')
@secure()
@minLength(32)
param jwtSecret string

@description('AES-256 key for credentials stored in the database. Changing it makes existing values unreadable.')
@secure()
@minLength(32)
@maxLength(32)
param encryptionKey string

@description('Never used to log in: the API requires an administrator password, but password logins are disabled (aad_auth_only). Random for every deployment.')
@secure()
param mysqlUnusedAdminPassword string = newGuid()

var baseName = 'shopizer-${environmentName}'
var uniqueSuffix = uniqueString(resourceGroup().id, environmentName)
var compactName = 'shopizer${environmentName}${take(uniqueSuffix, 8)}'
var databaseName = 'SALESMANAGER'
var databaseUser = 'shopizer'

module monitoring 'modules/monitoring.bicep' = {
  name: 'monitoring'
  params: {
    name: 'log-${baseName}'
    location: location
    tags: tags
  }
}

module identities 'modules/identities.bicep' = {
  name: 'identities'
  params: {
    baseName: baseName
    location: location
    tags: tags
  }
}

module network 'modules/network.bicep' = {
  name: 'network'
  params: {
    baseName: baseName
    location: location
    tags: tags
  }
}

module registry 'modules/registry.bicep' = {
  name: 'registry'
  params: {
    name: 'cr${compactName}'
    location: location
    tags: tags
    pullPrincipalId: identities.outputs.app.principalId
  }
}

module keyVault 'modules/key-vault.bicep' = {
  name: 'key-vault'
  params: {
    name: 'kv${compactName}'
    location: location
    tags: tags
    readerPrincipalId: identities.outputs.app.principalId
    jwtSecret: jwtSecret
    encryptionKey: encryptionKey
  }
}

module storage 'modules/storage.bicep' = {
  name: 'storage'
  params: {
    name: 'st${compactName}'
    location: location
    tags: tags
    allowedSubnetId: network.outputs.containerAppsSubnetId
  }
}

module mysql 'modules/mysql.bicep' = {
  name: 'mysql'
  params: {
    name: 'mysql-${baseName}-${take(uniqueSuffix, 8)}'
    location: location
    tags: tags
    version: mysqlVersion
    skuName: mysqlSkuName
    skuTier: mysqlSkuTier
    storageSizeGB: mysqlStorageSizeGB
    backupRetentionDays: mysqlBackupRetentionDays
    highAvailability: mysqlHighAvailability
    subnetId: network.outputs.mysqlSubnetId
    privateDnsZoneId: network.outputs.mysqlPrivateDnsZoneId
    serverIdentityId: identities.outputs.mysqlServer.id
    entraAdminName: identities.outputs.mysqlAdmin.name
    entraAdminClientId: identities.outputs.mysqlAdmin.clientId
    unusedAdminPassword: mysqlUnusedAdminPassword
    databaseName: databaseName
    logAnalyticsWorkspaceId: monitoring.outputs.workspaceId
  }
}

module containerEnvironment 'modules/container-environment.bicep' = {
  name: 'container-environment'
  params: {
    name: 'cae-${baseName}'
    location: location
    tags: tags
    subnetId: network.outputs.containerAppsSubnetId
    logAnalyticsWorkspaceId: monitoring.outputs.workspaceId
    storageAccountName: storage.outputs.accountName
    shareName: storage.outputs.shareName
  }
}

module databaseUserJob 'modules/database-user-job.bicep' = {
  name: 'database-user-job'
  params: {
    name: 'job-${baseName}-dbuser'
    location: location
    tags: tags
    environmentId: containerEnvironment.outputs.id
    adminIdentityId: identities.outputs.mysqlAdmin.id
    adminIdentityName: identities.outputs.mysqlAdmin.name
    adminIdentityClientId: identities.outputs.mysqlAdmin.clientId
    mysqlHost: mysql.outputs.host
    databaseName: databaseName
    appUser: databaseUser
    appIdentityClientId: identities.outputs.app.clientId
  }
}

module containerApp 'modules/container-app.bicep' = if (!empty(containerImage)) {
  name: 'container-app'
  params: {
    name: 'ca-${baseName}'
    location: location
    tags: tags
    environmentId: containerEnvironment.outputs.id
    cmsStorageName: containerEnvironment.outputs.cmsStorageName
    image: containerImage
    registryLoginServer: registry.outputs.loginServer
    identityId: identities.outputs.app.id
    identityClientId: identities.outputs.app.clientId
    jwtSecretUri: keyVault.outputs.jwtSecretUri
    encryptionKeySecretUri: keyVault.outputs.encryptionKeySecretUri
    mysqlHost: mysql.outputs.host
    databaseName: databaseName
    databaseUser: databaseUser
    allowedIpRanges: allowedIpRanges
  }
}

output registryName string = registry.outputs.name
output registryLoginServer string = registry.outputs.loginServer
output databaseUserJobName string = databaseUserJob.outputs.name
output mysqlHost string = mysql.outputs.host
output applicationUrl string = containerApp.?outputs.url ?? ''
