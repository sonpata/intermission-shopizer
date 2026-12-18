param name string
param location string
param tags object
param environmentId string
param adminIdentityId string
param adminIdentityName string
param adminIdentityClientId string
param mysqlHost string
param databaseName string
param appUser string
param appIdentityClientId string

@description('Image with bash and the mysql client.')
param image string = 'docker.io/library/mysql:8.4'

// Runs inside the virtual network, the only place from where the server is reachable.
// Started manually: az containerapp job start
resource job 'Microsoft.App/jobs@2025-01-01' = {
  name: name
  location: location
  tags: tags
  identity: {
    type: 'UserAssigned'
    userAssignedIdentities: {
      '${adminIdentityId}': {}
    }
  }
  properties: {
    environmentId: environmentId
    workloadProfileName: 'Consumption'
    configuration: {
      triggerType: 'Manual'
      replicaTimeout: 300
      replicaRetryLimit: 1
      manualTriggerConfig: {
        parallelism: 1
        replicaCompletionCount: 1
      }
    }
    template: {
      containers: [
        {
          name: 'create-db-user'
          image: image
          command: ['/bin/bash', '-c']
          args: [loadTextContent('../scripts/create-db-user.sh')]
          resources: {
            cpu: json('0.25')
            memory: '0.5Gi'
          }
          env: [
            {
              name: 'MYSQL_HOST'
              value: mysqlHost
            }
            {
              name: 'MYSQL_DATABASE'
              value: databaseName
            }
            {
              name: 'ADMIN_USER'
              value: adminIdentityName
            }
            {
              name: 'ADMIN_CLIENT_ID'
              value: adminIdentityClientId
            }
            {
              name: 'APP_USER'
              value: appUser
            }
            {
              name: 'APP_CLIENT_ID'
              value: appIdentityClientId
            }
          ]
        }
      ]
    }
  }
}

output name string = job.name
