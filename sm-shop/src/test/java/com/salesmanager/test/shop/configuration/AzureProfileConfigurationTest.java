package com.salesmanager.test.shop.configuration;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.beans.factory.BeanDefinitionStoreException;
import org.springframework.beans.factory.config.PropertyPlaceholderConfigurer;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.beans.factory.xml.XmlBeanDefinitionReader;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;

import com.mysql.cj.conf.ConnectionUrl;
import com.mysql.cj.conf.HostInfo;
import com.mysql.cj.protocol.AuthenticationPlugin;

/**
 * Resolves the settings of the azure profile the way the application does. System properties stand
 * in for the environment variables of the container.
 */
public class AzureProfileConfigurationTest {

  private static final String HOST = "test.mysql.database.azure.com";
  private static final List<String> VARIABLES = Arrays.asList("AZURE_MYSQL_HOST", "AZURE_MYSQL_USER",
      "AZURE_CLIENT_ID", "SHOPIZER_SECRET_KEY", "SHOPIZER_JWT_SECRET");

  private final Map<String, String> previous = new HashMap<>();

  @Before
  public void setVariables() {
    VARIABLES.forEach(name -> previous.put(name, System.getProperty(name)));
    System.setProperty("AZURE_MYSQL_HOST", HOST);
    System.setProperty("AZURE_MYSQL_USER", "shopizer");
    System.setProperty("AZURE_CLIENT_ID", "test-client-id");
    System.setProperty("SHOPIZER_SECRET_KEY", "test-secret-key");
    System.setProperty("SHOPIZER_JWT_SECRET", "test-jwt-secret");
  }

  @After
  public void restoreVariables() {
    previous.forEach((name, value) -> {
      if (value == null) {
        System.clearProperty(name);
      } else {
        System.setProperty(name, value);
      }
    });
  }

  @Test
  public void connectsToMysqlWithEntraTokenInsteadOfPassword() throws Exception {
    DefaultListableBeanFactory settings = azureSettings();

    assertEquals("shopizer", settings.resolveEmbeddedValue("${db.user}"));
    assertEquals("", settings.resolveEmbeddedValue("${db.password}"));

    HostInfo host = ConnectionUrl
        .getConnectionUrlInstance(settings.resolveEmbeddedValue("${db.jdbcUrl}"), new Properties())
        .getMainHost();
    Map<String, String> options = host.getHostProperties();

    assertEquals(HOST, host.getHost());
    assertEquals("SALESMANAGER", host.getDatabase());
    assertEquals("VERIFY_IDENTITY", options.get("sslMode"));
    assertEquals("true", options.get("azure.managedIdentityEnabled"));
    assertEquals("test-client-id", options.get("azure.clientId"));

    String plugin = options.get("defaultAuthenticationPlugin");
    assertEquals(plugin, options.get("authenticationPlugins"));
    assertTrue(AuthenticationPlugin.class.isAssignableFrom(Class.forName(plugin)));
  }

  @Test
  public void secretsComeFromTheEnvironment() {
    DefaultListableBeanFactory settings = azureSettings();

    assertEquals("test-secret-key", settings.resolveEmbeddedValue("${secretKey}"));
    assertEquals("test-jwt-secret", settings.resolveEmbeddedValue("${jwt.secret}"));
  }

  @Test
  public void startupFailsWithoutSecrets() {
    System.clearProperty("SHOPIZER_SECRET_KEY");

    assertThrows(BeanDefinitionStoreException.class, this::azureSettings);
  }

  private DefaultListableBeanFactory azureSettings() {
    DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory();
    StandardEnvironment environment = new StandardEnvironment();
    environment.setActiveProfiles("azure");
    XmlBeanDefinitionReader reader = new XmlBeanDefinitionReader(beanFactory);
    reader.setEnvironment(environment);
    reader.loadBeanDefinitions(new ClassPathResource("spring/shopizer-core-config.xml"));
    beanFactory.getBean(PropertyPlaceholderConfigurer.class).postProcessBeanFactory(beanFactory);
    return beanFactory;
  }
}
