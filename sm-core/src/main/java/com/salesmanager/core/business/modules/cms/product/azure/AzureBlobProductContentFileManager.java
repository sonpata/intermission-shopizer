package com.salesmanager.core.business.modules.cms.product.azure;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLConnection;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.models.BlobHttpHeaders;
import com.azure.storage.blob.models.BlobItem;
import com.azure.storage.blob.models.ListBlobsOptions;
import com.azure.storage.blob.options.BlobParallelUploadOptions;
import com.salesmanager.core.business.constants.Constants;
import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.modules.cms.impl.AzureBlobCacheManagerImpl;
import com.salesmanager.core.business.modules.cms.product.ProductAssetsManager;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.file.ProductImageSize;
import com.salesmanager.core.model.catalog.product.image.ProductImage;
import com.salesmanager.core.model.content.FileContentType;
import com.salesmanager.core.model.content.ImageContentFile;
import com.salesmanager.core.model.content.OutputContentFile;

/**
 * Product content file manager with Azure Blob Storage.
 *
 * Product images are stored in the configured container under
 * products/{store}/{sku}/ with SMALL or LARGE sub-folders.
 */
public class AzureBlobProductContentFileManager implements ProductAssetsManager {

  private static final long serialVersionUID = 1L;

  private static final Logger LOGGER =
      LoggerFactory.getLogger(AzureBlobProductContentFileManager.class);

  private static final String ROOT_NAME = "products";

  private final static String SMALL = "SMALL";
  private final static String LARGE = "LARGE";

  private AzureBlobCacheManagerImpl cmsManager;

  @Override
  public List<OutputContentFile> getImages(String merchantStoreCode,
      FileContentType imageContentType) throws ServiceException {
    try {
      List<OutputContentFile> files = null;
      for (BlobItem item : listBlobs(nodePath(merchantStoreCode))) {
        if (files == null) {
          files = new ArrayList<OutputContentFile>();
        }
        String mimetype = URLConnection.guessContentTypeFromName(item.getName());
        if (!StringUtils.isBlank(mimetype)) {
          files.add(toOutputContentFile(
              container().getBlobClient(item.getName()).downloadContent().toBytes()));
        }
      }

      return files;
    } catch (final Exception e) {
      LOGGER.error("Error while getting files", e);
      throw new ServiceException(e);
    }
  }

  @Override
  public void removeImages(String merchantStoreCode) throws ServiceException {
    try {
      BlobContainerClient container = container();
      for (BlobItem item : listBlobs(nodePath(merchantStoreCode))) {
        container.getBlobClient(item.getName()).deleteIfExists();
      }

      LOGGER.info("Remove folder");
    } catch (final Exception e) {
      LOGGER.error("Error while removing folder", e);
      throw new ServiceException(e);
    }
  }

  @Override
  public void removeProductImage(ProductImage productImage) throws ServiceException {
    try {
      container()
          .getBlobClient(nodePath(productImage.getProduct().getMerchantStore().getCode(),
              productImage.getProduct().getSku()) + productImage.getProductImage())
          .deleteIfExists();

      LOGGER.info("Remove file");
    } catch (final Exception e) {
      LOGGER.error("Error while removing file", e);
      throw new ServiceException(e);
    }
  }

  @Override
  public void removeProductImages(Product product) throws ServiceException {
    try {
      BlobContainerClient container = container();
      for (BlobItem item : listBlobs(
          nodePath(product.getMerchantStore().getCode(), product.getSku()))) {
        container.getBlobClient(item.getName()).deleteIfExists();
      }

      LOGGER.info("Remove file");
    } catch (final Exception e) {
      LOGGER.error("Error while removing file", e);
      throw new ServiceException(e);
    }
  }

  @Override
  public OutputContentFile getProductImage(String merchantStoreCode, String productCode,
      String imageName) throws ServiceException {
    return null;
  }

  @Override
  public OutputContentFile getProductImage(String merchantStoreCode, String productCode,
      String imageName, ProductImageSize size) throws ServiceException {
    return null;
  }

  @Override
  public OutputContentFile getProductImage(ProductImage productImage) throws ServiceException {
    return null;
  }

  @Override
  public List<OutputContentFile> getImages(Product product) throws ServiceException {
    return null;
  }

  @Override
  public void addProductImage(ProductImage productImage, ImageContentFile contentImage)
      throws ServiceException {
    try {
      String nodePath = this.nodePath(productImage.getProduct().getMerchantStore().getCode(),
          productImage.getProduct().getSku(), contentImage);

      upload(nodePath + productImage.getProductImage(), contentImage.getFile(),
          new BlobHttpHeaders().setContentType(contentImage.getMimeType()));

      LOGGER.info("Product add file");
    } catch (final Exception e) {
      LOGGER.error("Error while adding file", e);
      throw new ServiceException(e);
    }
  }

  private BlobContainerClient container() {
    return cmsManager.getContainerClient();
  }

  private Iterable<BlobItem> listBlobs(String prefix) {
    return container().listBlobs(new ListBlobsOptions().setPrefix(prefix), null);
  }

  private void upload(String blobName, InputStream content, BlobHttpHeaders headers)
      throws IOException {
    container().getBlobClient(blobName)
        .uploadWithResponse(new BlobParallelUploadOptions(content).setHeaders(headers), null, null);
  }

  private static OutputContentFile toOutputContentFile(byte[] bytes) {
    ByteArrayOutputStream baos = new ByteArrayOutputStream(bytes.length);
    baos.write(bytes, 0, bytes.length);
    OutputContentFile ct = new OutputContentFile();
    ct.setFile(baos);
    return ct;
  }

  private String nodePath(String store) {
    return new StringBuilder().append(ROOT_NAME).append(Constants.SLASH).append(store)
        .append(Constants.SLASH).toString();
  }

  private String nodePath(String store, String product) {
    return nodePath(store) + product + Constants.SLASH;
  }

  private String nodePath(String store, String product, ImageContentFile contentImage) {
    StringBuilder sb = new StringBuilder();
    sb.append(nodePath(store, product));

    if (contentImage.getFileContentType().name().equals(FileContentType.PRODUCT.name())) {
      sb.append(SMALL);
    } else if (contentImage.getFileContentType().name().equals(FileContentType.PRODUCTLG.name())) {
      sb.append(LARGE);
    }

    return sb.append(Constants.SLASH).toString();
  }

  public AzureBlobCacheManagerImpl getCmsManager() {
    return cmsManager;
  }

  public void setCmsManager(AzureBlobCacheManagerImpl cmsManager) {
    this.cmsManager = cmsManager;
  }
}
