using '../main.bicep'

// Before the image exists: no application, the database is reachable for the administrator
param databaseAdminObjectId = '11111111-1111-1111-1111-111111111111'
param databaseAdminName = 'admin@example.com'
param adminIpAddress = '203.0.113.10'
param shopizerSecretKey = 'test-only'
param jwtSecret = 'test-only'
param shopizerAdminPassword = 'test-only'
