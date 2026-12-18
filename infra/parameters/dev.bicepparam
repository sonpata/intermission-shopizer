using '../main.bicep'

param environmentName = 'dev'
param tags = {
  application: 'shopizer'
  environment: 'dev'
}

// Empty for the first deployment, see README.md
param containerImage = readEnvironmentVariable('SHOPIZER_IMAGE', '')

// Comma separated CIDR ranges
param allowedIpRanges = filter(split(readEnvironmentVariable('SHOPIZER_ALLOWED_IPS', ''), ','), range => !empty(range))

param jwtSecret = readEnvironmentVariable('SHOPIZER_JWT_SECRET')
param encryptionKey = readEnvironmentVariable('SHOPIZER_SECRET_KEY')
