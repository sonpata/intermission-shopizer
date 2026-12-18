param baseName string
param location string
param tags object

type identityInfo = {
  id: string
  name: string
  clientId: string
  principalId: string
}

@description('Identity of the application. Least privilege: own database schema, image pull, secret read.')
resource app 'Microsoft.ManagedIdentity/userAssignedIdentities@2023-01-31' = {
  name: 'id-${baseName}-app'
  location: location
  tags: tags
}

@description('Entra administrator of the MySQL server. Only used by the job which creates the application user. MySQL limits the name to 32 characters.')
resource mysqlAdmin 'Microsoft.ManagedIdentity/userAssignedIdentities@2023-01-31' = {
  name: 'id-${baseName}-dbadmin'
  location: location
  tags: tags
}

@description('Attached to the MySQL server itself, which uses it to validate Entra principals.')
resource mysqlServer 'Microsoft.ManagedIdentity/userAssignedIdentities@2023-01-31' = {
  name: 'id-${baseName}-mysql'
  location: location
  tags: tags
}

output app identityInfo = {
  id: app.id
  name: app.name
  clientId: app.properties.clientId
  principalId: app.properties.principalId
}

output mysqlAdmin identityInfo = {
  id: mysqlAdmin.id
  name: mysqlAdmin.name
  clientId: mysqlAdmin.properties.clientId
  principalId: mysqlAdmin.properties.principalId
}

output mysqlServer identityInfo = {
  id: mysqlServer.id
  name: mysqlServer.name
  clientId: mysqlServer.properties.clientId
  principalId: mysqlServer.properties.principalId
}
