package com.salesmanager.core.business.modules.email;

import java.io.StringWriter;
import jakarta.inject.Inject;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailPreparationException;
import org.springframework.stereotype.Component;
import com.azure.communication.email.EmailClient;
import com.azure.communication.email.EmailClientBuilder;
import com.azure.communication.email.models.EmailMessage;
import freemarker.template.Configuration;
import freemarker.template.Template;
import freemarker.template.TemplateException;

/**
 * HTML email sender backed by Azure Communication Services Email.
 *
 * The sender address (Email.fromEmail) must use a domain that is verified in the
 * Azure Communication Services resource.
 */
@Component("acsEmailSender")
public class AzureCommunicationEmailSenderImpl implements EmailModule {

  @Inject
  private Configuration freemarkerMailConfiguration;

  @Value("${config.emailSender.acs.connectionString}")
  private String connectionString;

  private final static String TEMPLATE_PATH = "templates/email";

  // The plain text body for recipients whose email clients do not render HTML.
  static final String TEXTBODY = "This email was sent through Azure Communication Services.";

  private volatile EmailClient client;

  @Override
  public void send(Email email) throws Exception {
    if (StringUtils.isBlank(connectionString)) {
      throw new IllegalStateException("Azure Communication Services connection string is not configured");
    }

    EmailMessage message = new EmailMessage()
        .setSenderAddress(email.getFromEmail())
        .setToRecipients(email.getTo())
        .setSubject(email.getSubject())
        .setBodyHtml(prepareHtml(email))
        .setBodyPlainText(TEXTBODY);

    // Blocks until ACS reports the send as completed; throws if it failed.
    emailClient().beginSend(message).getFinalResult();
  }

  private EmailClient emailClient() {
    EmailClient c = client;
    if (c == null) {
      synchronized (this) {
        c = client;
        if (c == null) {
          c = new EmailClientBuilder().connectionString(connectionString).buildClient();
          client = c;
        }
      }
    }
    return c;
  }

  private String prepareHtml(Email email) throws Exception {
    freemarkerMailConfiguration.setClassForTemplateLoading(DefaultEmailSenderImpl.class, "/");
    Template htmlTemplate = freemarkerMailConfiguration.getTemplate(
        new StringBuilder(TEMPLATE_PATH).append("/").append(email.getTemplateName()).toString());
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
    // No per-store configuration for ACS; the connection string comes from shopizer-core.properties.
  }
}
