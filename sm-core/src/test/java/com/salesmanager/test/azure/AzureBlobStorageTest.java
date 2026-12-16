package com.salesmanager.test.azure;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assume.assumeNotNull;

import java.io.ByteArrayInputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;
import java.util.Properties;
import java.util.UUID;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.springframework.beans.factory.config.PropertyPlaceholderConfigurer;
import org.springframework.beans.factory.xml.XmlBeanDefinitionReader;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.io.ClassPathResource;

import com.azure.core.util.Context;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.models.PublicAccessType;
import com.salesmanager.core.business.modules.cms.content.ContentAssetsManager;
import com.salesmanager.core.business.modules.cms.impl.AzureBlobCacheManagerImpl;
import com.salesmanager.core.business.modules.cms.product.ProductAssetsManager;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.image.ProductImage;
import com.salesmanager.core.model.content.FileContentType;
import com.salesmanager.core.model.content.ImageContentFile;
import com.salesmanager.core.model.content.InputContentFile;
import com.salesmanager.core.model.merchant.MerchantStore;

/**
 * Integration test of the Azure CMS implementations. Skipped unless
 * AZURE_STORAGE_TEST_CONNECTION_STRING points to Azurite or a throwaway storage account.
 */
public class AzureBlobStorageTest {

  private static final byte[] DATA = {1, 2, 3, 4};

  private static GenericApplicationContext context;
  private static BlobContainerClient container;
  private static ContentAssetsManager content;
  private static ProductAssetsManager products;

  @BeforeClass
  public static void setUp() {
    String connectionString = System.getenv("AZURE_STORAGE_TEST_CONNECTION_STRING");
    assumeNotNull(connectionString);

    // load only the Azure beans of the real CMS wiring
    context = new GenericApplicationContext();
    new XmlBeanDefinitionReader(context)
        .loadBeanDefinitions(new ClassPathResource("spring/shopizer-core-cms.xml"));
    for (String name : context.getBeanDefinitionNames()) {
      if (!name.startsWith("azure")) {
        context.removeBeanDefinition(name);
      }
    }
    Properties properties = new Properties();
    properties.setProperty("config.cms.azure.container", "test-" + UUID.randomUUID());
    properties.setProperty("config.cms.azure.connectionString", connectionString);
    PropertyPlaceholderConfigurer placeholders = new PropertyPlaceholderConfigurer();
    placeholders.setProperties(properties);
    context.addBeanFactoryPostProcessor(placeholders);
    context.refresh();

    container = context.getBean("azureAssetsManager", AzureBlobCacheManagerImpl.class)
        .getContainerClient();
    container.createWithResponse(null, PublicAccessType.BLOB, null, Context.NONE);
    content = context.getBean("azureContentAssetsManager", ContentAssetsManager.class);
    products = context.getBean("azureProductAssetsManager", ProductAssetsManager.class);
  }

  @AfterClass
  public static void tearDown() {
    if (container != null) {
      container.delete();
      context.close();
    }
  }

  @Test
  public void contentFiles() throws Exception {
    content.addFile("A", Optional.empty(), file("page.css", FileContentType.STATIC_FILE));
    content.addFile("A", Optional.empty(), file("logo.png", FileContentType.LOGO));

    assertEquals(Arrays.asList("page.css"),
        content.getFileNames("A", Optional.empty(), FileContentType.STATIC_FILE));
    assertEquals(Arrays.asList("logo.png"),
        content.getFileNames("A", Optional.empty(), FileContentType.LOGO));
    assertArrayEquals(DATA, content
        .getFile("A", Optional.empty(), FileContentType.LOGO, "logo.png").getFile()
        .toByteArray());
    assertEquals(2,
        content.getFiles("A", Optional.empty(), FileContentType.STATIC_FILE).size());
    assertPublicContentType("files/A/LOGO/logo.png", "image/png");

    content.removeFile("A", FileContentType.LOGO, "logo.png", Optional.empty());
    content.removeFile("A", FileContentType.LOGO, "logo.png", Optional.empty());
    assertNull(content.getFileNames("A", Optional.empty(), FileContentType.LOGO));
    content.removeFiles("A", Optional.empty());
    assertNull(content.getFileNames("A", Optional.empty(), FileContentType.STATIC_FILE));
  }

  @Test
  public void productImages() throws Exception {
    ProductImage image = image("B", "sku1", "a.jpg");
    ProductImage other = image("B", "sku10", "a.jpg");
    for (ProductImage i : Arrays.asList(image, other)) {
      for (FileContentType type : Arrays.asList(FileContentType.PRODUCT,
          FileContentType.PRODUCTLG)) {
        ImageContentFile file = new ImageContentFile();
        file.setFileContentType(type);
        file.setFile(new ByteArrayInputStream(DATA));
        // no mime type, as for the resized images
        products.addProductImage(i, file);
      }
    }
    assertPublicContentType("products/B/sku1/SMALL/a.jpg", "image/jpeg");
    assertPublicContentType("products/B/sku1/LARGE/a.jpg", "image/jpeg");
    assertEquals(4, products.getImages("B", FileContentType.PRODUCT).size());

    products.removeProductImage(image);
    assertEquals(2, products.getImages("B", FileContentType.PRODUCT).size());
    // must not touch sku10
    products.removeProductImages(image.getProduct());
    assertEquals(2, products.getImages("B", FileContentType.PRODUCT).size());
    products.removeImages("B");
    assertNull(products.getImages("B", FileContentType.PRODUCT));
  }

  /** Reads the blob anonymously, the way a browser does. */
  private static void assertPublicContentType(String blob, String expected) throws Exception {
    HttpURLConnection connection = (HttpURLConnection) new URL(
        container.getBlobContainerUrl() + "/" + blob).openConnection();
    assertEquals(200, connection.getResponseCode());
    assertEquals(expected, connection.getContentType());
    connection.disconnect();
  }

  private static InputContentFile file(String name, FileContentType type) {
    InputContentFile file = new InputContentFile();
    file.setFileName(name);
    file.setFileContentType(type);
    file.setFile(new ByteArrayInputStream(DATA));
    return file;
  }

  private static ProductImage image(String store, String sku, String name) {
    MerchantStore merchant = new MerchantStore();
    merchant.setCode(store);
    Product product = new Product();
    product.setMerchantStore(merchant);
    product.setSku(sku);
    ProductImage image = new ProductImage();
    image.setProduct(product);
    image.setProductImage(name);
    return image;
  }
}
