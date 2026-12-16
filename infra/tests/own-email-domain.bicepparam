using '../main.bicep'

param databaseAdminObjectId = '11111111-1111-1111-1111-111111111111'
param databaseAdminName = 'admin@example.com'
param emailDomain = 'shop.example.com'
param emailDomainVerified = true
param emailSenders = ['contact', 'orders']
param databaseSku = { name: 'Standard_D2ads_v5', tier: 'GeneralPurpose' }
param databaseHighAvailability = true
