using 'main.bicep'

// Set by deploy.sh. Other settings of main.bicep can be added here.
param databaseAdminObjectId = readEnvironmentVariable('DATABASE_ADMIN_OBJECT_ID')
param databaseAdminName = readEnvironmentVariable('DATABASE_ADMIN_NAME')
param adminIpAddress = readEnvironmentVariable('ADMIN_IP_ADDRESS', '')
param containerImage = readEnvironmentVariable('CONTAINER_IMAGE', '')

param shopizerSecretKey = readEnvironmentVariable('SHOPIZER_SECRET_KEY', '')
param jwtSecret = readEnvironmentVariable('JWT_SECRET', '')
param shopizerAdminPassword = readEnvironmentVariable('SHOPIZER_ADMIN_PASSWORD', '')
