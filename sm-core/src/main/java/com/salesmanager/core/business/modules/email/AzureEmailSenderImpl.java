package com.salesmanager.core.business.modules.email;

import java.io.StringWriter;

import jakarta.inject.Inject;

import org.apache.commons.lang3.StringUtils;
import org.jsoup.Jsoup;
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
 * HTML email sender with Azure Communication Services Email
 * 
 * Signs in with the connection string if there is one, otherwise with DefaultAzureCredential on the endpoint. The
 * email address of the store has to be a sender address (MailFrom) of a domain connected to the Azure resource.
 */
@Component("azureEmailSender")
public class AzureEmailSenderImpl implements EmailModule {

  private static final String TEMPLATE_PATH = "templates/email";

  @Inject
  private Configuration freemarkerMailConfiguration;

  @Value("${config.emailSender.azure.endpoint:}")
  private String endpoint;

  @Value("${AZURE_COMMUNICATION_CONNECTION_STRING:}")
  private String connectionString;

  private EmailClient client;

  @Override
  public void send(Email email) throws Exception {

    String html = prepareHtml(email);

    EmailMessage message = new EmailMessage()
        .setSenderAddress(email.getFromEmail())
        .setToRecipients(email.getTo())
        .setSubject(email.getSubject())
        .setBodyHtml(html)
        // for recipients with non-HTML email clients
        .setBodyPlainText(Jsoup.parse(html).text());

    // Returns when Azure has accepted the message and throws if it is rejected. The delivery is not awaited, it can
    // take long and shows up in the logs of the Azure resource.
    client().beginSend(message);

  }

  /**
   * Created on first use, this bean also exists when another email sender is configured
   */
  private synchronized EmailClient client() {
    if (client == null) {
      EmailClientBuilder builder = new EmailClientBuilder();
      if (StringUtils.isNotBlank(connectionString)) {
        builder.connectionString(connectionString);
      } else if (StringUtils.isNotBlank(endpoint)) {
        builder.endpoint(endpoint).credential(new DefaultAzureCredentialBuilder().build());
      } else {
        throw new IllegalStateException("Azure Communication Services is not configured, set"
            + " AZURE_COMMUNICATION_CONNECTION_STRING or config.emailSender.azure.endpoint");
      }
      client = builder.buildClient();
    }
    return client;
  }

  private String prepareHtml(Email email) throws Exception {

    freemarkerMailConfiguration.setClassForTemplateLoading(DefaultEmailSenderImpl.class, "/");
    Template htmlTemplate = freemarkerMailConfiguration.getTemplate(new StringBuilder(TEMPLATE_PATH)
        .append("/").append(email.getTemplateName()).toString());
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
    // smtp settings of the store, not used here
  }

}
