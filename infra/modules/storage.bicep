// NFS file share for the app's files (product images, downloads).
// NFS over a private endpoint needs no account key; an SMB mount would.
param name string
param location string
param tags object
param privateEndpointSubnetId string
param vnetId string

resource account 'Microsoft.Storage/storageAccounts@2025-06-01' = {
  name: name
  location: location
  tags: tags
  kind: 'FileStorage'
  sku: { name: 'Premium_LRS' }
  properties: {
    allowSharedKeyAccess: false
    allowBlobPublicAccess: false
    publicNetworkAccess: 'Disabled'
    minimumTlsVersion: 'TLS1_2'
    // Plain NFS 4.1 is not HTTPS; traffic stays inside the virtual network.
    supportsHttpsTrafficOnly: false
  }
}

resource fileService 'Microsoft.Storage/storageAccounts/fileServices@2025-06-01' = {
  parent: account
  name: 'default'
}

resource share 'Microsoft.Storage/storageAccounts/fileServices/shares@2025-06-01' = {
  parent: fileService
  name: 'files'
  properties: {
    enabledProtocols: 'NFS'
    shareQuota: 100
    rootSquash: 'NoRootSquash'
  }
}

module privateEndpoint 'private-endpoint.bicep' = {
  name: 'storage-private-endpoint'
  params: {
    name: 'pe-${name}'
    location: location
    tags: tags
    subnetId: privateEndpointSubnetId
    vnetId: vnetId
    targetId: account.id
    groupId: 'file'
    dnsZoneName: 'privatelink.file.${environment().suffixes.storage}'
  }
}

output accountName string = account.name
output shareName string = share.name
