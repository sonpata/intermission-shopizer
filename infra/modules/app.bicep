// Shop hosting: App Service (Linux container) with the user-assigned managed identity used
// for passwordless database access, VNet integration to reach the private MySQL server, and
// the application settings the "azure" Spring profile needs.

@description('Azure region')
param location string

@description('Globally unique web app name')
param appName string

@description('App Service plan name')
param planName string

@description('Container image, for example shopizerecomm/shopizer:3.2.7')
param appImage string

@description('Subnet delegated to Microsoft.Web/serverFarms')
param appSubnetId string

@description('Resource ID of the user-assigned managed identity')
param identityId string

@description('Client ID of the user-assigned managed identity (AZURE_CLIENT_ID for DefaultAzureCredential)')
param identityClientId string

@description('Name of the managed identity, which is the Entra user name in MySQL')
param dbUser string

@description('MySQL server fully qualified domain name')
param dbHost string

// Secret URIs in Key Vault. The app reads them through Key Vault references, so no secret
// value is stored in the app settings. The app identity has the Key Vault Secrets User role.
@description('Key Vault secret URI for config.cms.azure.connectionString')
param blobSecretUri string

@description('Key Vault secret URI for config.emailSender.acs.connectionString')
param acsSecretUri string

@description('Key Vault secret URI for SHOPIZER_SECRET_KEY')
param shopizerSecretUri string

@description('Key Vault secret URI for JWT_SECRET')
param jwtSecretUri string

param tags object = {}

resource plan 'Microsoft.Web/serverfarms@2023-12-01' = {
  name: planName
  location: location
  tags: tags
  kind: 'linux'
  sku: {
    // B1 is the lowest tier that supports regional VNet integration
    name: 'B1'
    tier: 'Basic'
  }
  properties: {
    reserved: true
  }
}

resource app 'Microsoft.Web/sites@2023-12-01' = {
  name: appName
  location: location
  tags: tags
  kind: 'app,linux,container'
  identity: {
    type: 'UserAssigned'
    userAssignedIdentities: {
      '${identityId}': {}
    }
  }
  properties: {
    serverFarmId: plan.id
    httpsOnly: true
    virtualNetworkSubnetId: appSubnetId
    vnetRouteAllEnabled: true
    siteConfig: {
      linuxFxVersion: 'DOCKER|${appImage}'
      alwaysOn: true
      ftpsState: 'Disabled'
      minTlsVersion: '1.2'
      http20Enabled: true
      appSettings: [
        {
          name: 'WEBSITES_PORT'
          value: '8080'
        }
        {
          name: 'SPRING_PROFILES_ACTIVE'
          value: 'azure'
        }
        {
          name: 'AZURE_CLIENT_ID'
          value: identityClientId
        }
        {
          name: 'DB_HOST'
          value: dbHost
        }
        {
          name: 'DB_USER'
          value: dbUser
        }
        {
          name: 'SHOPIZER_SECRET_KEY'
          value: '@Microsoft.KeyVault(SecretUri=${shopizerSecretUri})'
        }
        {
          name: 'JWT_SECRET'
          value: '@Microsoft.KeyVault(SecretUri=${jwtSecretUri})'
        }
        {
          name: 'config.cms.method'
          value: 'azure'
        }
        {
          name: 'config.cms.azure.container'
          value: 'shopizer'
        }
        {
          name: 'config.cms.azure.connectionString'
          value: '@Microsoft.KeyVault(SecretUri=${blobSecretUri})'
        }
        {
          name: 'config.emailSender'
          value: 'acs'
        }
        {
          name: 'config.emailSender.acs.connectionString'
          value: '@Microsoft.KeyVault(SecretUri=${acsSecretUri})'
        }
      ]
    }
  }
}

output defaultHostName string = app.properties.defaultHostName
