param name string
param location string
param tags object
param environmentId string
param environmentDomain string
param storageName string
param identityId string
param identityClientId string
param registryServer string
param image string
param jdbcUrl string
param databaseUser string
param externalIngress bool

var url = 'https://${name}.${externalIngress ? '' : 'internal.'}${environmentDomain}'

resource app 'Microsoft.App/containerApps@2025-01-01' = {
  name: name
  location: location
  tags: tags
  identity: {
    type: 'UserAssigned'
    userAssignedIdentities: { '${identityId}': {} }
  }
  properties: {
    environmentId: environmentId
    workloadProfileName: 'Consumption'
    configuration: {
      activeRevisionsMode: 'Single'
      ingress: {
        external: externalIngress
        targetPort: 8080
        allowInsecure: false
      }
      registries: [ { server: registryServer, identity: identityId } ]
    }
    template: {
      containers: [
        {
          name: 'shopizer'
          image: image
          resources: { cpu: json('1.0'), memory: '2Gi' }
          env: [
            { name: 'SPRING_PROFILES_ACTIVE', value: 'azure' }
            { name: 'DB_JDBC_URL', value: jdbcUrl }
            { name: 'DB_USER', value: databaseUser }
            { name: 'AZURE_CLIENT_ID', value: identityClientId }
            { name: 'CMS_CONTENT_URL', value: url }
            { name: 'JAVA_TOOL_OPTIONS', value: '-XX:MaxRAMPercentage=70' }
          ]
          volumeMounts: [ { volumeName: 'files', mountPath: '/files' } ]
          probes: [
            // The first start creates the schema, so allow up to five minutes.
            { type: 'Startup', tcpSocket: { port: 8080 }, periodSeconds: 30, failureThreshold: 10 }
            // Liveness does not check the database: a DB outage must not restart the app.
            { type: 'Liveness', tcpSocket: { port: 8080 }, periodSeconds: 30 }
            { type: 'Readiness', httpGet: { path: '/actuator/health', port: 8080 }, periodSeconds: 15, timeoutSeconds: 5 }
          ]
        }
      ]
      volumes: [ { name: 'files', storageType: 'NfsAzureFile', storageName: storageName } ]
      // The cache and file store are local to one instance, so do not scale out.
      scale: { minReplicas: 1, maxReplicas: 1 }
    }
  }
}

output url string = url
