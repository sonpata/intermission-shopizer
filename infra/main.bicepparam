using './main.bicep'

param mysqlEntraAdminLogin = readEnvironmentVariable('MYSQL_ADMIN_LOGIN', 'admin@example.com')
param mysqlEntraAdminObjectId = readEnvironmentVariable('MYSQL_ADMIN_OBJECT_ID', '00000000-0000-0000-0000-000000000000')
param deployApp = bool(readEnvironmentVariable('DEPLOY_APP', 'false'))
param imageTag = readEnvironmentVariable('IMAGE_TAG', 'latest')
param externalIngress = bool(readEnvironmentVariable('EXTERNAL_INGRESS', 'false'))
