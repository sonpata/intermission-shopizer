package com.salesmanager.core.business.modules.email;

import java.io.StringWriter;

import javax.inject.Inject;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailPreparationException;
import org.springframework.stereotype.Component;

import com.azure.communication.email.EmailClient;
import com.azure.communication.email.EmailClientBuilder;
import com.azure.communication.email.models.EmailMessage;
import com.azure.identity.DefaultAzureCredentialBuilder;

import freemarker.template.Configuration;
import freemarker.template.Template;
import freemarker.template.TemplateException;

/**
 * HTML email sender using Azure Communication Services Email.
 * <p>
 * The sender address ({@link Email#getFromEmail()}) has to be a MailFrom address of a domain
 * connected to the Communication Services resource.
 */
@Component("azureEmailSender")
public class AzureEmailSenderImpl implements EmailModule {

  private static final String TEMPLATE_PATH = "templates/email";

  /** Body for recipients with non-HTML email clients. */
  static final String TEXTBODY = "This email was sent through Azure Communication Services.";

  @Inject
  private Configuration freemarkerMailConfiguration;

  @Value("${config.emailSender.azure.connectionString:}")
  private String connectionString;

  @Value("${config.emailSender.azure.endpoint:}")
  private String endpoint;

  private volatile EmailClient client;

  @Override
  public void send(Email email) throws Exception {
    EmailMessage message = new EmailMessage()
        .setSenderAddress(email.getFromEmail())
        .setToRecipients(email.getTo())
        .setSubject(email.getSubject())
        .setBodyHtml(prepareHtml(email))
        .setBodyPlainText(TEXTBODY);
    // Throws if the service rejects the request. Delivery is asynchronous and is not awaited.
    client().beginSend(message);
  }

  private EmailClient client() {
    EmailClient current = client;
    if (current == null) {
      synchronized (this) {
        current = client;
        if (current == null) {
          current = buildClient();
          client = current;
        }
      }
    }
    return current;
  }

  private EmailClient buildClient() {
    EmailClientBuilder builder = new EmailClientBuilder();
    if (StringUtils.isNotBlank(connectionString)) {
      builder.connectionString(connectionString);
    } else if (StringUtils.isNotBlank(endpoint)) {
      builder.endpoint(endpoint).credential(new DefaultAzureCredentialBuilder().build());
    } else {
      throw new IllegalStateException(
          "Set config.emailSender.azure.connectionString or config.emailSender.azure.endpoint");
    }
    return builder.buildClient();
  }

  private String prepareHtml(Email email) throws Exception {
    freemarkerMailConfiguration.setClassForTemplateLoading(DefaultEmailSenderImpl.class, "/");
    Template htmlTemplate = freemarkerMailConfiguration
        .getTemplate(TEMPLATE_PATH + "/" + email.getTemplateName());
    final StringWriter htmlWriter = new StringWriter();
    try {
      htmlTemplate.process(email.getTemplateTokens(), htmlWriter);
    } catch (TemplateException e) {
      throw new MailPreparationException("Can't generate HTML mail", e);
    }
    return htmlWriter.toString();
  }

  @Override
  public void setEmailConfig(EmailConfig emailConfig) {
    // SMTP settings from the admin console do not apply
  }

}
