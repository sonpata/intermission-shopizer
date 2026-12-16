metadata description = 'Azure Communication Services Email.'

param namePrefix string
param suffix string
param dataLocation string
param customDomain string
param customDomainVerified bool
param senders string[]

@description('Identity that sends email.')
param senderPrincipalId string

var communicationAndEmailServiceOwner = subscriptionResourceId(
  'Microsoft.Authorization/roleDefinitions',
  '09976791-48a7-449e-bb21-39d1a415f350'
)
var useCustomDomain = !empty(customDomain) && customDomainVerified

resource emailService 'Microsoft.Communication/emailServices@2025-09-01' = {
  name: 'email-${namePrefix}-${suffix}'
  location: 'global'
  properties: {
    dataLocation: dataLocation
  }
}

resource azureDomain 'Microsoft.Communication/emailServices/domains@2025-09-01' = {
  parent: emailService
  name: 'AzureManagedDomain'
  location: 'global'
  properties: {
    domainManagement: 'AzureManaged'
    userEngagementTracking: 'Disabled'
  }
}

resource ownDomain 'Microsoft.Communication/emailServices/domains@2025-09-01' = if (!empty(customDomain)) {
  parent: emailService
  // the condition above does not prevent the validation of the name
  name: empty(customDomain) ? 'unused.example' : customDomain
  location: 'global'
  properties: {
    domainManagement: 'CustomerManaged'
    userEngagementTracking: 'Disabled'
  }

  @batchSize(1)
  resource senderNames 'senderUsernames' = [
    for sender in (useCustomDomain ? senders : []): {
      name: sender
      properties: {
        username: sender
        displayName: sender
      }
    }
  ]
}

resource communicationService 'Microsoft.Communication/communicationServices@2025-09-01' = {
  name: 'acs-${namePrefix}-${suffix}'
  location: 'global'
  properties: {
    dataLocation: dataLocation
    // Azure rejects domains that are not verified
    linkedDomains: useCustomDomain ? [azureDomain.id, ownDomain.id] : [azureDomain.id]
  }
}

resource sender 'Microsoft.Authorization/roleAssignments@2022-04-01' = {
  scope: communicationService
  name: guid(communicationService.id, senderPrincipalId, communicationAndEmailServiceOwner)
  properties: {
    principalId: senderPrincipalId
    principalType: 'ServicePrincipal'
    roleDefinitionId: communicationAndEmailServiceOwner
  }
}

output endpoint string = 'https://${communicationService.properties.hostName}'
output azureSenderAddress string = 'DoNotReply@${azureDomain.properties.mailFromSenderDomain}'
output verificationRecords object = ownDomain.?properties.verificationRecords ?? {}
