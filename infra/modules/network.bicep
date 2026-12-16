metadata description = 'Virtual network for the application and the private endpoint of the database.'

param location string
param namePrefix string

resource network 'Microsoft.Network/virtualNetworks@2026-01-01' = {
  name: 'vnet-${namePrefix}'
  location: location
  properties: {
    addressSpace: {
      addressPrefixes: ['10.20.0.0/22']
    }
    subnets: [
      {
        name: 'snet-apps'
        properties: {
          addressPrefix: '10.20.0.0/23'
          delegations: [
            {
              name: 'container-apps'
              properties: {
                serviceName: 'Microsoft.App/environments'
              }
            }
          ]
        }
      }
      {
        name: 'snet-private-endpoints'
        properties: {
          addressPrefix: '10.20.2.0/27'
        }
      }
    ]
  }

  resource apps 'subnets' existing = {
    name: 'snet-apps'
  }

  resource privateEndpoints 'subnets' existing = {
    name: 'snet-private-endpoints'
  }
}

// In the virtual network, the public host name of the server leads to the private endpoint through this zone
resource mysqlZone 'Microsoft.Network/privateDnsZones@2024-06-01' = {
  name: 'privatelink.mysql.database.azure.com'
  location: 'global'

  resource link 'virtualNetworkLinks' = {
    name: network.name
    location: 'global'
    properties: {
      registrationEnabled: false
      virtualNetwork: {
        id: network.id
      }
    }
  }
}

output appSubnetId string = network::apps.id
output privateEndpointSubnetId string = network::privateEndpoints.id
output mysqlPrivateDnsZoneId string = mysqlZone.id
