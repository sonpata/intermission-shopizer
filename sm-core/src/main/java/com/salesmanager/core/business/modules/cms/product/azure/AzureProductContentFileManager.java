package com.salesmanager.core.business.modules.cms.product.azure;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.azure.storage.blob.models.BlobErrorCode;
import com.azure.storage.blob.models.BlobStorageException;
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
 * Product images management with Azure Blob Storage.
 * Images are stored in products/[store]/[sku]/[SMALL|LARGE]/[image name]
 */
public class AzureProductContentFileManager implements ProductAssetsManager {

  private static final long serialVersionUID = 1L;

  private static final Logger LOGGER = LoggerFactory.getLogger(AzureProductContentFileManager.class);

  private static final String ROOT_NAME = "products";

  private transient AzureBlobCacheManagerImpl cmsManager;

  @Override
  public List<OutputContentFile> getImages(String merchantStoreCode, FileContentType imageContentType)
      throws ServiceException {
    return downloadAll(nodePath(merchantStoreCode));
  }

  @Override
  public List<OutputContentFile> getImages(Product product) throws ServiceException {
    return downloadAll(nodePath(product.getMerchantStore().getCode(), product.getSku()));
  }

  @Override
  public OutputContentFile getProductImage(String merchantStoreCode, String productCode, String imageName)
      throws ServiceException {
    return getProductImage(merchantStoreCode, productCode, imageName, ProductImageSize.SMALL);
  }

  @Override
  public OutputContentFile getProductImage(ProductImage productImage) throws ServiceException {
    // the original image is the large one
    Product product = productImage.getProduct();
    return getProductImage(product.getMerchantStore().getCode(), product.getSku(),
        productImage.getProductImage(), ProductImageSize.LARGE);
  }

  /** @return null when the image does not exist */
  @Override
  public OutputContentFile getProductImage(String merchantStoreCode, String productCode, String imageName,
      ProductImageSize size) throws ServiceException {
    try {
      OutputContentFile file = cmsManager.download(nodePath(merchantStoreCode, productCode, size) + imageName);
      file.setFileName(imageName);
      return file;
    } catch (final Exception e) {
      if (e instanceof BlobStorageException
          && BlobErrorCode.BLOB_NOT_FOUND.equals(((BlobStorageException) e).getErrorCode())) {
        return null;
      }
      LOGGER.error("Error while getting image", e);
      throw new ServiceException(e);
    }
  }

  @Override
  public void addProductImage(ProductImage productImage, ImageContentFile contentImage) throws ServiceException {
    try {
      Product product = productImage.getProduct();
      ProductImageSize size = FileContentType.PRODUCTLG == contentImage.getFileContentType()
          ? ProductImageSize.LARGE : ProductImageSize.SMALL;
      cmsManager.upload(
          nodePath(product.getMerchantStore().getCode(), product.getSku(), size) + productImage.getProductImage(),
          contentImage.getFile(), contentImage.getMimeType());
    } catch (final Exception e) {
      LOGGER.error("Error while adding image", e);
      throw new ServiceException(e);
    }
  }

  @Override
  public void removeProductImage(ProductImage productImage) throws ServiceException {
    try {
      Product product = productImage.getProduct();
      for (ProductImageSize size : ProductImageSize.values()) {
        cmsManager.delete(
            nodePath(product.getMerchantStore().getCode(), product.getSku(), size) + productImage.getProductImage());
      }
    } catch (final Exception e) {
      LOGGER.error("Error while removing image", e);
      throw new ServiceException(e);
    }
  }

  @Override
  public void removeProductImages(Product product) throws ServiceException {
    removeAll(nodePath(product.getMerchantStore().getCode(), product.getSku()));
  }

  @Override
  public void removeImages(String merchantStoreCode) throws ServiceException {
    removeAll(nodePath(merchantStoreCode));
  }

  private List<OutputContentFile> downloadAll(String prefix) throws ServiceException {
    try {
      List<OutputContentFile> files = new ArrayList<>();
      for (String blobName : cmsManager.list(prefix)) {
        files.add(cmsManager.download(blobName));
      }
      return files;
    } catch (final Exception e) {
      LOGGER.error("Error while getting images", e);
      throw new ServiceException(e);
    }
  }

  private void removeAll(String prefix) throws ServiceException {
    try {
      cmsManager.deleteAll(prefix);
    } catch (final Exception e) {
      LOGGER.error("Error while removing images", e);
      throw new ServiceException(e);
    }
  }

  private String nodePath(String store) {
    return ROOT_NAME + Constants.SLASH + store + Constants.SLASH;
  }

  private String nodePath(String store, String sku) {
    return nodePath(store) + sku + Constants.SLASH;
  }

  private String nodePath(String store, String sku, ProductImageSize size) {
    return nodePath(store, sku) + size.name() + Constants.SLASH;
  }

  public AzureBlobCacheManagerImpl getCmsManager() {
    return cmsManager;
  }

  public void setCmsManager(AzureBlobCacheManagerImpl cmsManager) {
    this.cmsManager = cmsManager;
  }

}
