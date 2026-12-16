metadata description = 'Key Vault with the secrets that are not for Azure services: encryption key, token key, first admin password.'

param location string
param vaultName string

@description('Identity that reads the secrets.')
param readerPrincipalId string

@secure()
param shopizerSecretKey string
@secure()
param jwtSecret string
@secure()
param shopizerAdminPassword string

var keyVaultSecretsUser = subscriptionResourceId(
  'Microsoft.Authorization/roleDefinitions',
  '4633458b-17de-408a-b874-0445c86b69e6'
)

resource vault 'Microsoft.KeyVault/vaults@2025-05-01' = {
  name: vaultName
  location: location
  properties: {
    tenantId: tenant().tenantId
    sku: {
      family: 'A'
      name: 'standard'
    }
    enableRbacAuthorization: true
    // Without the encryption key, the payment, shipping and email settings in the database are lost
    enableSoftDelete: true
    softDeleteRetentionInDays: 90
    enablePurgeProtection: true
  }
}

// Never overwritten, see above

@onlyIfNotExists()
resource secretKey 'Microsoft.KeyVault/vaults/secrets@2025-05-01' = if (!empty(shopizerSecretKey)) {
  parent: vault
  name: 'shopizer-secret-key'
  properties: {
    value: shopizerSecretKey
  }
}

@onlyIfNotExists()
resource tokenKey 'Microsoft.KeyVault/vaults/secrets@2025-05-01' = if (!empty(jwtSecret)) {
  parent: vault
  name: 'jwt-secret'
  properties: {
    value: jwtSecret
  }
}

@onlyIfNotExists()
resource adminPassword 'Microsoft.KeyVault/vaults/secrets@2025-05-01' = if (!empty(shopizerAdminPassword)) {
  parent: vault
  name: 'shopizer-admin-password'
  properties: {
    value: shopizerAdminPassword
  }
}

resource reader 'Microsoft.Authorization/roleAssignments@2022-04-01' = {
  scope: vault
  name: guid(vault.id, readerPrincipalId, keyVaultSecretsUser)
  properties: {
    principalId: readerPrincipalId
    principalType: 'ServicePrincipal'
    roleDefinitionId: keyVaultSecretsUser
  }
}

output vaultName string = vault.name
output vaultUri string = vault.properties.vaultUri
