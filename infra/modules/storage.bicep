// Storage account for the shop CMS (Azure Blob Storage, config.cms.method=azure).
// The app creates its container on first use with anonymous blob read, which needs
// public blob access and shared-key access on the account.

@description('Azure region')
param location string

@description('Prefix used to build the account name')
param namePrefix string

param tags object = {}

// Storage account names: 3 to 24 lowercase letters and digits, globally unique.
var accountName = take(toLower('${namePrefix}st${uniqueString(resourceGroup().id)}'), 24)

resource account 'Microsoft.Storage/storageAccounts@2023-05-01' = {
  name: accountName
  location: location
  tags: tags
  kind: 'StorageV2'
  sku: {
    name: 'Standard_LRS'
  }
  properties: {
    accessTier: 'Hot'
    minimumTlsVersion: 'TLS1_2'
    supportsHttpsTrafficOnly: true
    allowBlobPublicAccess: true
    allowSharedKeyAccess: true
  }
}

output accountName string = account.name
