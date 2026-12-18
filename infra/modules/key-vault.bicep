param name string
param location string
param tags object

@description('Principal allowed to read secrets.')
param readerPrincipalId string

@secure()
param jwtSecret string

@secure()
param encryptionKey string

var secretsUserRoleId = '4633458b-17de-408a-b874-0445c86b69e6'

resource vault 'Microsoft.KeyVault/vaults@2023-07-01' = {
  name: name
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
    enablePurgeProtection: true
  }

  resource jwt 'secrets' = {
    name: 'jwt-secret'
    properties: {
      value: jwtSecret
    }
  }

  resource encryption 'secrets' = {
    name: 'encryption-key'
    properties: {
      value: encryptionKey
    }
  }
}

resource secretsUser 'Microsoft.Authorization/roleAssignments@2022-04-01' = {
  name: guid(vault.id, readerPrincipalId, secretsUserRoleId)
  scope: vault
  properties: {
    principalId: readerPrincipalId
    principalType: 'ServicePrincipal'
    roleDefinitionId: subscriptionResourceId('Microsoft.Authorization/roleDefinitions', secretsUserRoleId)
  }
}

#disable-next-line outputs-should-not-contain-secrets // URI only, not the value
output jwtSecretUri string = vault::jwt.properties.secretUri
output encryptionKeySecretUri string = vault::encryption.properties.secretUri
