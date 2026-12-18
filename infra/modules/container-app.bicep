param name string
param location string
param tags object
param environmentId string
param cmsStorageName string
param image string
param registryLoginServer string
param identityId string
param identityClientId string
param jwtSecretUri string
param encryptionKeySecretUri string
param mysqlHost string
param databaseName string
param databaseUser string
param allowedIpRanges string[]

var port = 8080
var cmsMountPath = '/mnt/cms'

resource app 'Microsoft.App/containerApps@2025-01-01' = {
  name: name
  location: location
  tags: tags
  identity: {
    type: 'UserAssigned'
    userAssignedIdentities: {
      '${identityId}': {}
    }
  }
  properties: {
    managedEnvironmentId: environmentId
    workloadProfileName: 'Consumption'
    configuration: {
      activeRevisionsMode: 'Single'
      ingress: {
        external: true
        targetPort: port
        allowInsecure: false
        ipSecurityRestrictions: [
          for (range, i) in allowedIpRanges: {
            name: 'allow-${i}'
            action: 'Allow'
            ipAddressRange: range
          }
        ]
      }
      registries: [
        {
          server: registryLoginServer
          identity: identityId
        }
      ]
      secrets: [
        {
          name: 'jwt-secret'
          keyVaultUrl: jwtSecretUri
          identity: identityId
        }
        {
          name: 'encryption-key'
          keyVaultUrl: encryptionKeySecretUri
          identity: identityId
        }
      ]
    }
    template: {
      // Exactly one replica: the Hibernate second level cache and the CMS file store are local
      // to the process, several replicas would serve stale data and corrupt the store.
      scale: {
        minReplicas: 1
        maxReplicas: 1
      }
      volumes: [
        {
          name: 'cms'
          storageType: 'NfsAzureFile'
          storageName: cmsStorageName
        }
      ]
      containers: [
        {
          name: 'shopizer'
          image: image
          resources: {
            cpu: json('1.0')
            memory: '2Gi'
          }
          env: [
            {
              name: 'SPRING_PROFILES_ACTIVE'
              value: 'azure'
            }
            {
              name: 'JAVA_TOOL_OPTIONS'
              value: '-XX:MaxRAMPercentage=70'
            }
            {
              name: 'AZURE_CLIENT_ID'
              value: identityClientId
            }
            {
              name: 'AZURE_MYSQL_HOST'
              value: mysqlHost
            }
            {
              name: 'AZURE_MYSQL_DATABASE'
              value: databaseName
            }
            {
              name: 'AZURE_MYSQL_USER'
              value: databaseUser
            }
            {
              name: 'CMS_LOCATION'
              value: cmsMountPath
            }
            {
              name: 'SHOPIZER_JWT_SECRET'
              secretRef: 'jwt-secret'
            }
            {
              name: 'SHOPIZER_SECRET_KEY'
              secretRef: 'encryption-key'
            }
          ]
          volumeMounts: [
            {
              volumeName: 'cms'
              mountPath: cmsMountPath
            }
          ]
          probes: [
            {
              // Creates the schema and reference data on the first start: allow up to 10 minutes
              type: 'Startup'
              httpGet: {
                path: '/actuator/health/liveness'
                port: port
              }
              periodSeconds: 20
              failureThreshold: 30
            }
            {
              type: 'Liveness'
              httpGet: {
                path: '/actuator/health/liveness'
                port: port
              }
              periodSeconds: 15
              timeoutSeconds: 5
            }
            {
              type: 'Readiness'
              httpGet: {
                path: '/actuator/health/readiness'
                port: port
              }
              periodSeconds: 10
              timeoutSeconds: 5
            }
          ]
        }
      ]
    }
  }
}

output url string = 'https://${app.properties.configuration.ingress.fqdn}'
