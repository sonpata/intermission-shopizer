param name string
param location string
param tags object

@description('Only subnet with access to the file share.')
param allowedSubnetId string

// NFS instead of SMB: access is granted by network, so no storage account key is needed
resource account 'Microsoft.Storage/storageAccounts@2023-05-01' = {
  name: name
  location: location
  tags: tags
  kind: 'FileStorage'
  sku: {
    name: 'Premium_LRS'
  }
  properties: {
    allowSharedKeyAccess: false
    allowBlobPublicAccess: false
    minimumTlsVersion: 'TLS1_2'
    // Has to be off for NFS, traffic stays in the virtual network / Azure backbone
    supportsHttpsTrafficOnly: false
    networkAcls: {
      defaultAction: 'Deny'
      bypass: 'None'
      virtualNetworkRules: [
        {
          id: allowedSubnetId
          action: 'Allow'
        }
      ]
    }
  }

  resource fileServices 'fileServices' = {
    name: 'default'

    resource share 'shares' = {
      name: 'cms'
      properties: {
        enabledProtocols: 'NFS'
        // The container runs as root and creates its own directories
        rootSquash: 'NoRootSquash'
        shareQuota: 100
      }
    }
  }
}

output accountName string = account.name
output shareName string = account::fileServices::share.name
