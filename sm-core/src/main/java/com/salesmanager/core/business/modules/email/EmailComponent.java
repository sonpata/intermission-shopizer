package com.salesmanager.core.business.modules.email;

import jakarta.inject.Inject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component("htmlEmailSender")
public class EmailComponent implements HtmlEmailSender {
  
  @Value("${config.emailSender}")
  private String emailSender;

  @Inject
  private EmailModule defaultEmailSender;

  @Inject
  private EmailModule acsEmailSender;

  @Override
  public void send(Email email) throws Exception {
    switch(emailSender)
    {
        case "default":
          defaultEmailSender.send(email);
            break;
        case "acs":
          acsEmailSender.send(email);
            break; 
        default: 
            throw new Exception("No email implementation for " + emailSender); 
    }
    
  }

  @Override
  public void setEmailConfig(EmailConfig emailConfig) {
    switch(emailSender) 
    { 
        case "default": 
          defaultEmailSender.setEmailConfig(emailConfig);
            break; 
        case "acs":
          acsEmailSender.setEmailConfig(emailConfig);
            break; 
        default: 
 
    }
    
  }



}
