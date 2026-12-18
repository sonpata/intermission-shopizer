param name string
param location string
param tags object
param subnetId string
param logAnalyticsWorkspaceId string
param storageAccountName string
param shareName string

resource environment 'Microsoft.App/managedEnvironments@2025-01-01' = {
  name: name
  location: location
  tags: tags
  properties: {
    vnetConfiguration: {
      infrastructureSubnetId: subnetId
      internal: false
    }
    // Sent by the diagnostic setting below, which needs no workspace key
    appLogsConfiguration: {
      destination: 'azure-monitor'
    }
    workloadProfiles: [
      {
        name: 'Consumption'
        workloadProfileType: 'Consumption'
      }
    ]
  }

  resource cmsStorage 'storages' = {
    name: 'cms'
    properties: {
      nfsAzureFile: {
        server: '${storageAccountName}.file.${az.environment().suffixes.storage}'
        shareName: '/${storageAccountName}/${shareName}'
        accessMode: 'ReadWrite'
      }
    }
  }
}

resource diagnostics 'Microsoft.Insights/diagnosticSettings@2021-05-01-preview' = {
  name: 'log-analytics'
  scope: environment
  properties: {
    workspaceId: logAnalyticsWorkspaceId
    logs: [
      {
        category: 'ContainerAppConsoleLogs'
        enabled: true
      }
      {
        category: 'ContainerAppSystemLogs'
        enabled: true
      }
    ]
  }
}

output id string = environment.id
output cmsStorageName string = environment::cmsStorage.name
