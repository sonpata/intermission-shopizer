using './main.bicep'

// Replace the placeholders with your environment's values before deploying.
param namePrefix = 'shopizer'
param location = 'canadacentral'
param acsDataLocation = 'United States'
param appImage = 'shopizerecomm/shopizer:3.2.7'

param mysqlAdminObjectId = '00000000-0000-0000-0000-000000000000'
param mysqlAdminPrincipalName = '<entra-admin-group-display-name>'

// Provided at deploy time: export SHOPIZER_SECRET_KEY=<16 digits> before running the deployment
param shopizerSecretKey = readEnvironmentVariable('SHOPIZER_SECRET_KEY', '')
