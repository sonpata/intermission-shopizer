// Key Vault for the application secrets. Access is by Azure RBAC only (no access policies).
// The app's managed identity gets "Key Vault Secrets User", which lets it read secrets and
// nothing else. The deployer needs "Key Vault Secrets Officer" to create the secrets (see README).

@description('Azure region')
param location string

@description('Prefix used to build the vault name')
param namePrefix string

@description('Principal ID of the app managed identity')
param appPrincipalId string

@secure()
@description('Blob Storage connection string, stored as config-cms-azure-connection-string')
param blobConnectionString string

@secure()
@description('ACS connection string, stored as config-email-acs-connection-string')
param acsConnectionString string

@secure()
@minLength(16)
@description('Shopizer secretKey, stored as shopizer-secret-key')
param shopizerSecretKey string

@secure()
@minLength(32)
@description('JWT signing secret, stored as jwt-secret')
param jwtSecret string

param tags object = {}

// Key Vault names: 3 to 24 characters, letters, digits and hyphens, globally unique.
var vaultName = take('${namePrefix}kv${uniqueString(resourceGroup().id)}', 24)

// Built-in role "Key Vault Secrets User"
var secretsUserRoleId = '4633458b-17de-408a-b874-0445c86b69e6'

resource vault 'Microsoft.KeyVault/vaults@2023-07-01' = {
  name: vaultName
  location: location
  tags: tags
  properties: {
    tenantId: tenant().tenantId
    sku: {
      family: 'A'
      name: 'standard'
    }
    enableRbacAuthorization: true
    enableSoftDelete: true
    softDeleteRetentionInDays: 90
    enabledForTemplateDeployment: false
  }
}

resource blobSecret 'Microsoft.KeyVault/vaults/secrets@2023-07-01' = {
  parent: vault
  name: 'config-cms-azure-connection-string'
  tags: tags
  properties: {
    value: blobConnectionString
  }
}

resource acsSecret 'Microsoft.KeyVault/vaults/secrets@2023-07-01' = {
  parent: vault
  name: 'config-email-acs-connection-string'
  tags: tags
  properties: {
    value: acsConnectionString
  }
}

resource shopizerSecret 'Microsoft.KeyVault/vaults/secrets@2023-07-01' = {
  parent: vault
  name: 'shopizer-secret-key'
  tags: tags
  properties: {
    value: shopizerSecretKey
  }
}

resource jwtSecretResource 'Microsoft.KeyVault/vaults/secrets@2023-07-01' = {
  parent: vault
  name: 'jwt-secret'
  tags: tags
  properties: {
    value: jwtSecret
  }
}

resource appSecretsUser 'Microsoft.Authorization/roleAssignments@2022-04-01' = {
  name: guid(vault.id, appPrincipalId, secretsUserRoleId)
  scope: vault
  properties: {
    principalId: appPrincipalId
    principalType: 'ServicePrincipal'
    roleDefinitionId: subscriptionResourceId('Microsoft.Authorization/roleDefinitions', secretsUserRoleId)
  }
}

// Versionless URIs, so the app picks up a rotated secret on its next read.
output blobSecretUri string = blobSecret.properties.secretUri
output acsSecretUri string = acsSecret.properties.secretUri
output shopizerSecretUri string = shopizerSecret.properties.secretUri
output jwtSecretUri string = jwtSecretResource.properties.secretUri
output vaultName string = vault.name
