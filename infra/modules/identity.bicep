param namePrefix string
param location string
param tags object

// The app signs in to MySQL and pulls its image with this identity.
resource app 'Microsoft.ManagedIdentity/userAssignedIdentities@2024-11-30' = {
  name: 'id-${namePrefix}-app'
  location: location
  tags: tags
}

// MySQL uses this identity to look up Entra principals. It needs Microsoft Graph
// permissions, which Bicep cannot grant here (see infra/README.md).
resource mysql 'Microsoft.ManagedIdentity/userAssignedIdentities@2024-11-30' = {
  name: 'id-${namePrefix}-mysql'
  location: location
  tags: tags
}

output appIdentityId string = app.id
output appClientId string = app.properties.clientId
output appPrincipalId string = app.properties.principalId
output mysqlIdentityId string = mysql.id
