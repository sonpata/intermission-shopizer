metadata description = 'Blob storage for images, static content and downloads.'

param location string
param accountName string

@description('Identity that reads and writes the files.')
param contributorPrincipalId string

var storageBlobDataContributor = subscriptionResourceId(
  'Microsoft.Authorization/roleDefinitions',
  'ba92f5b4-2d11-453d-a403-e96b0029c9fe'
)

resource account 'Microsoft.Storage/storageAccounts@2026-04-01' = {
  name: accountName
  location: location
  kind: 'StorageV2'
  sku: {
    name: 'Standard_LRS'
  }
  properties: {
    accessTier: 'Hot'
    minimumTlsVersion: 'TLS1_2'
    supportsHttpsTrafficOnly: true
    allowSharedKeyAccess: false
    // Browsers load the files directly from the container
    allowBlobPublicAccess: true
    publicNetworkAccess: 'Enabled'
  }

  resource blobs 'blobServices' = {
    name: 'default'
    properties: {
      deleteRetentionPolicy: {
        enabled: true
        days: 14
      }
      containerDeleteRetentionPolicy: {
        enabled: true
        days: 14
      }
    }

    resource container 'containers' = {
      name: 'shopizer'
      properties: {
        // Single files can be read without login, but the container cannot be listed
        publicAccess: 'Blob'
      }
    }
  }
}

resource contributor 'Microsoft.Authorization/roleAssignments@2022-04-01' = {
  scope: account::blobs::container
  name: guid(account::blobs::container.id, contributorPrincipalId, storageBlobDataContributor)
  properties: {
    principalId: contributorPrincipalId
    principalType: 'ServicePrincipal'
    roleDefinitionId: storageBlobDataContributor
  }
}

// Without the / at the end of primaryEndpoints.blob, the application appends the container
output endpoint string = 'https://${account.name}.blob.${az.environment().suffixes.storage}'
output containerName string = account::blobs::container.name
