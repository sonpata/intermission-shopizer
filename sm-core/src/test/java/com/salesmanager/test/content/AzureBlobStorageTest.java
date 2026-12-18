package com.salesmanager.test.content;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobServiceClientBuilder;
import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.modules.cms.content.azure.AzureStaticContentAssetsManagerImpl;
import com.salesmanager.core.business.modules.cms.impl.AzureBlobCacheManagerImpl;
import com.salesmanager.core.business.modules.cms.product.azure.AzureProductContentFileManager;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.file.ProductImageSize;
import com.salesmanager.core.model.catalog.product.image.ProductImage;
import com.salesmanager.core.model.content.FileContentType;
import com.salesmanager.core.model.content.ImageContentFile;
import com.salesmanager.core.model.content.InputContentFile;
import com.salesmanager.core.model.content.OutputContentFile;
import com.salesmanager.core.model.merchant.MerchantStore;

/**
 * Runs against a storage account or the Azurite emulator, skipped unless
 * AZURE_STORAGE_TEST_CONNECTION_STRING is set. Uses its own temporary container.
 */
public class AzureBlobStorageTest {

  private static final String STORE = "DEFAULT";
  private static final Optional<String> NO_PATH = Optional.empty();

  private BlobContainerClient container;
  private final AzureStaticContentAssetsManagerImpl content = new AzureStaticContentAssetsManagerImpl();
  private final AzureProductContentFileManager products = new AzureProductContentFileManager();

  @Before
  public void createContainer() {
    String connectionString = System.getenv("AZURE_STORAGE_TEST_CONNECTION_STRING");
    Assume.assumeTrue(connectionString != null);
    String name = "test-" + UUID.randomUUID();
    container = new BlobServiceClientBuilder().connectionString(connectionString).buildClient()
        .createBlobContainer(name);
    AzureBlobCacheManagerImpl manager = new AzureBlobCacheManagerImpl(name, "", connectionString);
    content.setCmsManager(manager);
    products.setCmsManager(manager);
  }

  @After
  public void deleteContainer() {
    if (container != null) {
      container.delete();
    }
  }

  @Test
  public void contentFiles() throws Exception {
    assertEquals(Collections.emptyList(), content.getFileNames(STORE, NO_PATH, FileContentType.IMAGE));

    content.addFiles(STORE, NO_PATH, Arrays.asList(file(FileContentType.IMAGE, "a b.png", "image/png", "v1"),
        file(FileContentType.LOGO, "logo.png", "image/png", "logo")));
    // overwrites
    content.addFile(STORE, NO_PATH, file(FileContentType.IMAGE, "a b.png", "image/png", "v2"));
    content.addFile("OTHER", NO_PATH, file(FileContentType.IMAGE, "other.png", null, "other"));

    assertEquals(Collections.singletonList("a b.png"), content.getFileNames(STORE, NO_PATH, FileContentType.IMAGE));
    assertEquals(Collections.singletonList("logo.png"), content.getFileNames(STORE, NO_PATH, FileContentType.LOGO));
    assertContent("v2", content.getFile(STORE, NO_PATH, FileContentType.IMAGE, "a b.png"));
    List<OutputContentFile> files = content.getFiles(STORE, NO_PATH, FileContentType.IMAGE);
    assertEquals(1, files.size());
    assertContent("v2", files.get(0));

    // same blob names as with S3, contentUrl depends on them
    assertTrue(container.getBlobClient("files/DEFAULT/LOGO/logo.png").exists());
    assertEquals("image/png", container.getBlobClient("files/DEFAULT/a b.png").getProperties().getContentType());
    assertEquals("image/png", container.getBlobClient("files/OTHER/other.png").getProperties().getContentType());

    content.removeFile(STORE, FileContentType.IMAGE, "a b.png", NO_PATH);
    content.removeFile(STORE, FileContentType.IMAGE, "a b.png", NO_PATH);
    assertThrows(ServiceException.class, () -> content.getFile(STORE, NO_PATH, FileContentType.IMAGE, "a b.png"));

    content.removeFiles(STORE, NO_PATH);
    assertEquals(Collections.emptyList(), content.getFileNames(STORE, NO_PATH, FileContentType.LOGO));
    assertEquals(1, content.getFileNames("OTHER", NO_PATH, FileContentType.IMAGE).size());
  }

  @Test
  public void productImages() throws Exception {
    ProductImage first = image("SKU1", "1.jpg");
    ProductImage second = image("SKU1", "2.jpg");
    ProductImage otherProduct = image("SKU10", "1.jpg");
    for (ProductImage image : Arrays.asList(first, second, otherProduct)) {
      products.addProductImage(image, imageFile(FileContentType.PRODUCTLG, "large"));
      products.addProductImage(image, imageFile(FileContentType.PRODUCT, "small"));
    }

    assertTrue(container.getBlobClient("products/DEFAULT/SKU1/SMALL/1.jpg").exists());
    assertEquals("image/jpeg",
        container.getBlobClient("products/DEFAULT/SKU1/LARGE/1.jpg").getProperties().getContentType());
    assertContent("small", products.getProductImage(STORE, "SKU1", "1.jpg", ProductImageSize.SMALL));
    assertContent("large", products.getProductImage(first));
    assertNull(products.getProductImage(STORE, "SKU1", "missing.jpg", ProductImageSize.SMALL));
    assertEquals(4, products.getImages(first.getProduct()).size());
    assertEquals(6, products.getImages(STORE, FileContentType.PRODUCT).size());

    products.removeProductImage(first);
    assertNull(products.getProductImage(first));
    assertEquals(2, products.getImages(first.getProduct()).size());

    products.removeProductImages(first.getProduct());
    assertEquals(0, products.getImages(first.getProduct()).size());
    assertEquals(2, products.getImages(otherProduct.getProduct()).size());

    products.removeImages(STORE);
    assertEquals(0, products.getImages(STORE, FileContentType.PRODUCT).size());
  }

  private static void assertContent(String expected, OutputContentFile file) {
    assertNotNull(file);
    assertArrayEquals(expected.getBytes(), file.getFile().toByteArray());
  }

  private static InputContentFile file(FileContentType type, String name, String mimeType, String data) {
    InputContentFile file = new InputContentFile();
    file.setFileContentType(type);
    file.setFileName(name);
    file.setMimeType(mimeType);
    file.setFile(new ByteArrayInputStream(data.getBytes()));
    return file;
  }

  private static ImageContentFile imageFile(FileContentType type, String data) {
    ImageContentFile file = new ImageContentFile();
    file.setFileContentType(type);
    file.setFile(new ByteArrayInputStream(data.getBytes()));
    return file;
  }

  private static ProductImage image(String sku, String name) {
    MerchantStore store = new MerchantStore();
    store.setCode(STORE);
    Product product = new Product();
    product.setMerchantStore(store);
    product.setSku(sku);
    ProductImage image = new ProductImage();
    image.setProduct(product);
    image.setProductImage(name);
    return image;
  }

}
