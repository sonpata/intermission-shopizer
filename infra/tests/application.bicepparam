using '../main.bicep'

// Normal operation: no public access to the database, secrets are not passed any more
param databaseAdminObjectId = '11111111-1111-1111-1111-111111111111'
param databaseAdminName = 'admin@example.com'
param containerImage = 'example.azurecr.io/shopizer:1'
