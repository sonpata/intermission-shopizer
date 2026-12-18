using '../main.bicep'

param environmentName = 'prod'
param tags = {
  application: 'shopizer'
  environment: 'prod'
}

// Empty for the first deployment, see README.md
param containerImage = readEnvironmentVariable('SHOPIZER_IMAGE', '')

// Comma separated CIDR ranges
param allowedIpRanges = filter(split(readEnvironmentVariable('SHOPIZER_ALLOWED_IPS', ''), ','), range => !empty(range))

param jwtSecret = readEnvironmentVariable('SHOPIZER_JWT_SECRET')
param encryptionKey = readEnvironmentVariable('SHOPIZER_SECRET_KEY')

param mysqlSkuName = 'Standard_D2ds_v4'
param mysqlSkuTier = 'GeneralPurpose'
param mysqlStorageSizeGB = 64
param mysqlBackupRetentionDays = 30
param mysqlHighAvailability = true
