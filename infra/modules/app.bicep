metadata description = 'The Shopizer application.'

param location string
param appName string
param environmentId string

@description('Identity for the database, storage, email, secrets and registry.')
param identityId string
param image string
param registryServer string
param vaultUri string

@description('Settings for the Spring profile azure.')
param environmentVariables { *: string }

// environment variable: secret in the Key Vault
var secretVariables = {
  SHOPIZER_SECRET_KEY: 'shopizer-secret-key'
  JWT_SECRET: 'jwt-secret'
  SHOPIZER_ADMIN_PASSWORD: 'shopizer-admin-password'
}

resource app 'Microsoft.App/containerApps@2026-01-01' = {
  name: appName
  location: location
  identity: {
    type: 'UserAssigned'
    userAssignedIdentities: {
      '${identityId}': {}
    }
  }
  properties: {
    environmentId: environmentId
    workloadProfileName: 'Consumption'
    configuration: {
      activeRevisionsMode: 'Single'
      ingress: {
        external: true
        targetPort: 8080
        transport: 'auto'
        allowInsecure: false
      }
      registries: [
        {
          server: registryServer
          identity: identityId
        }
      ]
      secrets: [
        for secret in items(secretVariables): {
          name: secret.value
          keyVaultUrl: '${vaultUri}secrets/${secret.value}'
          identity: identityId
        }
      ]
    }
    template: {
      containers: [
        {
          name: 'shopizer'
          image: image
          resources: {
            cpu: json('1.0')
            memory: '2Gi'
          }
          env: concat(
            [
              {
                name: 'SPRING_PROFILES_ACTIVE'
                value: 'azure'
              }
              {
                name: 'AZURE_TOKEN_CREDENTIALS'
                value: 'ManagedIdentityCredential'
              }
              {
                name: 'JAVA_TOOL_OPTIONS'
                value: '-XX:MaxRAMPercentage=70'
              }
            ],
            map(items(environmentVariables), variable => {
              name: variable.key
              value: variable.value
            }),
            map(items(secretVariables), variable => {
              name: variable.key
              secretRef: variable.value
            })
          )
          probes: [
            {
              type: 'Startup'
              httpGet: {
                path: '/actuator/health/ping'
                port: 8080
              }
              periodSeconds: 10
              timeoutSeconds: 5
              // the first start creates the tables, up to 5 minutes
              failureThreshold: 30
            }
            {
              type: 'Liveness'
              httpGet: {
                path: '/actuator/health/ping'
                port: 8080
              }
              periodSeconds: 30
              timeoutSeconds: 5
              failureThreshold: 3
            }
            {
              type: 'Readiness'
              httpGet: {
                path: '/actuator/health'
                port: 8080
              }
              periodSeconds: 10
              timeoutSeconds: 5
              failureThreshold: 3
            }
          ]
        }
      ]
      // One instance: the Hibernate and Infinispan caches are not shared between instances
      scale: {
        minReplicas: 1
        maxReplicas: 1
      }
    }
  }
}

output url string = 'https://${app.properties.configuration.ingress.fqdn}'
