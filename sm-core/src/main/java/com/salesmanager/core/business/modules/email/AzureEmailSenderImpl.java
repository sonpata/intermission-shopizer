package com.salesmanager.core.business.modules.email;

import java.io.StringWriter;
import javax.inject.Inject;
import org.apache.commons.lang3.StringUtils;
import org.jsoup.Jsoup;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailPreparationException;
import org.springframework.stereotype.Component;
import com.azure.communication.email.EmailClient;
import com.azure.communication.email.EmailClientBuilder;
import com.azure.communication.email.models.EmailAddress;
import com.azure.communication.email.models.EmailMessage;
import com.azure.identity.DefaultAzureCredentialBuilder;
import freemarker.template.Configuration;
import freemarker.template.Template;
import freemarker.template.TemplateException;

/**
 * Azure Communication Services HTML email sender
 *
 * Authenticates with the connection string when there is one, otherwise with
 * DefaultAzureCredential (managed identity, environment variables, Azure CLI...)
 * against the configured endpoint.
 */
@Component("azureEmailSender")
public class AzureEmailSenderImpl implements EmailModule {

  private final static String TEMPLATE_PATH = "templates/email";

  @Inject
  private Configuration freemarkerMailConfiguration;

  @Value("${config.emailSender.azure.endpoint:}")
  private String endpoint;

  @Value("${AZURE_COMMUNICATION_CONNECTION_STRING:}")
  private String connectionString;

  /**
   * Azure only accepts senders (MailFrom addresses) declared on a verified
   * domain. When set, this address sends all emails and the store address is
   * used for replies.
   */
  @Value("${config.emailSender.azure.senderAddress:}")
  private String senderAddress;

  private EmailClient client;

  @Override
  public void send(Email email) throws Exception {

    String html = prepareHtml(email);

    EmailMessage message = new EmailMessage()
        .setSenderAddress(StringUtils.defaultIfBlank(senderAddress, email.getFromEmail()))
        .setToRecipients(email.getTo())
        .setSubject(email.getSubject())
        .setBodyHtml(html)
        // for recipients with non-HTML email clients
        .setBodyPlainText(Jsoup.parse(html).text());

    if (StringUtils.isNotBlank(senderAddress) && StringUtils.isNotBlank(email.getFromEmail())) {
      message.setReplyTo(new EmailAddress(email.getFromEmail()));
    }

    // Returns once Azure has accepted the message, delivery is asynchronous.
    // Rejected requests (credentials, sender, recipient format) throw here.
    client().beginSend(message);

  }

  /**
   * Built on first use since this bean exists whatever the email sender is. The
   * client is thread safe and holds the connection pool, so it is shared.
   */
  private synchronized EmailClient client() {
    if (client == null) {
      EmailClientBuilder builder = new EmailClientBuilder();
      if (StringUtils.isNotBlank(connectionString)) {
        builder.connectionString(connectionString);
      } else if (StringUtils.isNotBlank(endpoint)) {
        builder.endpoint(endpoint).credential(new DefaultAzureCredentialBuilder().build());
      } else {
        throw new IllegalStateException(
            "Azure email requires AZURE_COMMUNICATION_CONNECTION_STRING or config.emailSender.azure.endpoint");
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
    // the SMTP settings of the store do not apply to Azure

  }

}
