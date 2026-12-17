param name string
param location string
param tags object
param subnetId string
param logAnalyticsId string
param storageAccountName string
param shareName string

resource env 'Microsoft.App/managedEnvironments@2025-01-01' = {
  name: name
  location: location
  tags: tags
  properties: {
    vnetConfiguration: { infrastructureSubnetId: subnetId, internal: false }
    workloadProfiles: [ { name: 'Consumption', workloadProfileType: 'Consumption' } ]
    // Logs go through diagnostic settings, so no workspace shared key is needed.
    appLogsConfiguration: { destination: 'azure-monitor' }
  }
}

resource files 'Microsoft.App/managedEnvironments/storages@2025-01-01' = {
  parent: env
  name: 'files'
  properties: {
    nfsAzureFile: {
      server: '${storageAccountName}.file.${environment().suffixes.storage}'
      shareName: '/${storageAccountName}/${shareName}'
      accessMode: 'ReadWrite'
    }
  }
}

// The newer versions offered by the linter are older and lack category groups.
#disable-next-line use-recent-api-versions
resource diagnostics 'Microsoft.Insights/diagnosticSettings@2021-05-01-preview' = {
  scope: env
  name: 'to-log-analytics'
  properties: {
    workspaceId: logAnalyticsId
    logs: [ { categoryGroup: 'allLogs', enabled: true } ]
  }
}

output environmentId string = env.id
output defaultDomain string = env.properties.defaultDomain
output storageName string = files.name
