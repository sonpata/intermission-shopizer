metadata description = 'All Azure resources of Shopizer. The application signs in everywhere with a managed identity.'

targetScope = 'resourceGroup'

@description('Region of all regional resources.')
param location string = resourceGroup().location

@description('Start of the resource names. Lowercase letters and digits, starts with a letter.')
@minLength(3)
@maxLength(10)
param namePrefix string = 'shopizer'

@description('Object id of the Microsoft Entra user or group that administers the database.')
@minLength(36)
@maxLength(36)
param databaseAdminObjectId string

@description('Name of this user (user principal name) or group.')
@minLength(1)
param databaseAdminName string

@description('Public IPv4 address that may reach the database, to create the database user. Empty: only reachable from the virtual network.')
param adminIpAddress string = ''

@description('Compute size of the database.')
param databaseSku { name: string, tier: 'Burstable' | 'GeneralPurpose' | 'MemoryOptimized' } = {
  name: 'Standard_B2s'
  tier: 'Burstable'
}

@description('Zone redundant standby server. Not available with the tier Burstable.')
param databaseHighAvailability bool = false

@description('Where Azure Communication Services stores its data.')
param emailDataLocation string = 'Europe'

@description('Own domain to send email from. Empty: only the domain provided by Azure.')
param emailDomain string = ''

@description('Set to true when the DNS records in the output emailDomainVerificationRecords exist and the domain is verified. Uses the domain for sending.')
param emailDomainVerified bool = false

@description('Sender addresses in emailDomain, one for the email address of each store. Only the part before the @.')
param emailSenders string[] = []

@description('Image of the application, for example <registry>.azurecr.io/shopizer:1. Empty: everything except the application is deployed.')
param containerImage string = ''

@description('Encrypts the settings in the database, 32 random bytes in Base64. Only for the first deployment, an existing secret is kept.')
@secure()
param shopizerSecretKey string = ''

@description('Signs the API tokens, 64 random bytes in Base64. Only for the first deployment, an existing secret is kept.')
@secure()
param jwtSecret string = ''

@description('First password of admin@shopizer.com, at least 12 characters. Only for the first deployment, an existing secret is kept.')
@secure()
param shopizerAdminPassword string = ''

var suffix = uniqueString(resourceGroup().id)

resource appIdentity 'Microsoft.ManagedIdentity/userAssignedIdentities@2024-11-30' = {
  name: 'id-${namePrefix}-app'
  location: location
}

module network 'modules/network.bicep' = {
  params: {
    location: location
    namePrefix: namePrefix
  }
}

module database 'modules/mysql.bicep' = {
  params: {
    location: location
    serverName: 'mysql-${namePrefix}-${suffix}'
    identityName: 'id-${namePrefix}-mysql'
    adminObjectId: databaseAdminObjectId
    adminName: databaseAdminName
    adminIpAddress: adminIpAddress
    sku: databaseSku
    highAvailability: databaseHighAvailability
    privateEndpointSubnetId: network.outputs.privateEndpointSubnetId
    privateDnsZoneId: network.outputs.mysqlPrivateDnsZoneId
  }
}

module storage 'modules/storage.bicep' = {
  params: {
    location: location
    accountName: take('st${namePrefix}${suffix}', 24)
    contributorPrincipalId: appIdentity.properties.principalId
  }
}

module email 'modules/email.bicep' = {
  params: {
    namePrefix: namePrefix
    suffix: suffix
    dataLocation: emailDataLocation
    customDomain: emailDomain
    customDomainVerified: emailDomainVerified
    senders: emailSenders
    senderPrincipalId: appIdentity.properties.principalId
  }
}

module keyVault 'modules/key-vault.bicep' = {
  params: {
    location: location
    vaultName: take('kv-${namePrefix}-${suffix}', 24)
    readerPrincipalId: appIdentity.properties.principalId
    shopizerSecretKey: shopizerSecretKey
    jwtSecret: jwtSecret
    shopizerAdminPassword: shopizerAdminPassword
  }
}

module registry 'modules/registry.bicep' = {
  params: {
    location: location
    registryName: 'cr${namePrefix}${suffix}'
    pullPrincipalId: appIdentity.properties.principalId
  }
}

module environment 'modules/app-environment.bicep' = {
  params: {
    location: location
    namePrefix: namePrefix
    subnetId: network.outputs.appSubnetId
  }
}

module app 'modules/app.bicep' = if (!empty(containerImage)) {
  params: {
    location: location
    appName: 'ca-${namePrefix}'
    environmentId: environment.outputs.environmentId
    identityId: appIdentity.id
    image: containerImage
    registryServer: registry.outputs.loginServer
    vaultUri: keyVault.outputs.vaultUri
    environmentVariables: {
      AZURE_CLIENT_ID: appIdentity.properties.clientId
      MYSQL_HOST: database.outputs.hostName
      MYSQL_DATABASE: database.outputs.databaseName
      MYSQL_USER: appIdentity.name
      AZURE_STORAGE_ENDPOINT: storage.outputs.endpoint
      AZURE_STORAGE_CONTAINER: storage.outputs.containerName
      AZURE_COMMUNICATION_ENDPOINT: email.outputs.endpoint
    }
  }
}

output databaseHost string = database.outputs.hostName
output databaseName string = database.outputs.databaseName

@description('Name and client id for the database user of the application.')
output appIdentityName string = appIdentity.name
output appIdentityClientId string = appIdentity.properties.clientId

@description('Needs permissions in Microsoft Graph to look up Entra users.')
output databaseIdentityPrincipalId string = database.outputs.identityPrincipalId

output registryName string = registry.outputs.registryName
output registryServer string = registry.outputs.loginServer
output keyVaultName string = keyVault.outputs.vaultName

@description('Sender address in the domain provided by Azure.')
output emailSenderAddress string = email.outputs.azureSenderAddress

@description('DNS records to create for emailDomain.')
output emailDomainVerificationRecords object = email.outputs.verificationRecords

output appUrl string = app.?outputs.url ?? ''
