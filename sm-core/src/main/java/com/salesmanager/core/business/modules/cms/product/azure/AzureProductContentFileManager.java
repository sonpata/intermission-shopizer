package com.salesmanager.core.business.modules.cms.product.azure;

import java.io.ByteArrayOutputStream;
import java.net.URLConnection;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.azure.storage.blob.BlobContainerClient;
import com.salesmanager.core.business.constants.Constants;
import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.modules.cms.impl.AzureBlobCacheManagerImpl;
import com.salesmanager.core.business.modules.cms.impl.AzureBlobUtils;
import com.salesmanager.core.business.modules.cms.impl.CMSManager;
import com.salesmanager.core.business.modules.cms.product.ProductAssetsManager;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.file.ProductImageSize;
import com.salesmanager.core.model.catalog.product.image.ProductImage;
import com.salesmanager.core.model.content.FileContentType;
import com.salesmanager.core.model.content.ImageContentFile;
import com.salesmanager.core.model.content.OutputContentFile;

/**
 * Product content file manager with Azure Blob Storage
 */
public class AzureProductContentFileManager implements ProductAssetsManager {

  private static final long serialVersionUID = 1L;

  private static final Logger LOGGER =
      LoggerFactory.getLogger(AzureProductContentFileManager.class);

  private static final String ROOT_NAME = "products";
  private static final String SMALL = "SMALL";
  private static final String LARGE = "LARGE";

  private AzureBlobCacheManagerImpl cmsManager;

  @Override
  public List<OutputContentFile> getImages(String merchantStoreCode,
      FileContentType imageContentType) throws ServiceException {
    try {
      List<OutputContentFile> files = null;
      for (String blobName : AzureBlobUtils.list(container(), nodePath(merchantStoreCode))) {
        if (files == null) {
          files = new ArrayList<>();
        }
        String mimetype = URLConnection.guessContentTypeFromName(blobName);
        if (StringUtils.isNotBlank(mimetype)) {
          byte[] bytes = AzureBlobUtils.download(container(), blobName);
          ByteArrayOutputStream baos = new ByteArrayOutputStream(bytes.length);
          baos.write(bytes, 0, bytes.length);
          OutputContentFile file = new OutputContentFile();
          file.setFile(baos);
          file.setFileName(blobName.substring(blobName.lastIndexOf('/') + 1));
          file.setMimeType(mimetype);
          files.add(file);
        }
      }
      return files;
    } catch (final Exception e) {
      LOGGER.error("Error while getting files", e);
      throw new ServiceException(e);
    }
  }

  @Override
  public void addProductImage(ProductImage productImage, ImageContentFile contentImage)
      throws ServiceException {
    try {
      String size = null;
      if (contentImage.getFileContentType() == FileContentType.PRODUCT) {
        size = SMALL;
      } else if (contentImage.getFileContentType() == FileContentType.PRODUCTLG) {
        size = LARGE;
      }
      String path = nodePath(productImage.getProduct())
          + StringUtils.defaultString(size) + Constants.SLASH;
      AzureBlobUtils.upload(container(), path + productImage.getProductImage(),
          contentImage.getFile(), contentImage.getMimeType());
    } catch (final Exception e) {
      LOGGER.error("Error while adding file", e);
      throw new ServiceException(e);
    }
  }

  @Override
  public void removeImages(String merchantStoreCode) throws ServiceException {
    try {
      AzureBlobUtils.deleteFolder(container(), nodePath(merchantStoreCode));
    } catch (final Exception e) {
      LOGGER.error("Error while removing folder", e);
      throw new ServiceException(e);
    }
  }

  @Override
  public void removeProductImage(ProductImage productImage) throws ServiceException {
    try {
      String path = nodePath(productImage.getProduct());
      for (String size : new String[] {SMALL, LARGE}) {
        AzureBlobUtils.delete(container(),
            path + size + Constants.SLASH + productImage.getProductImage());
      }
    } catch (final Exception e) {
      LOGGER.error("Error while removing file", e);
      throw new ServiceException(e);
    }
  }

  @Override
  public void removeProductImages(Product product) throws ServiceException {
    try {
      AzureBlobUtils.deleteFolder(container(), nodePath(product));
    } catch (final Exception e) {
      LOGGER.error("Error while removing files", e);
      throw new ServiceException(e);
    }
  }

  // Single images are served to browsers directly from the container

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

  private String nodePath(String store) {
    return ROOT_NAME + Constants.SLASH + store + Constants.SLASH;
  }

  private String nodePath(Product product) {
    return nodePath(product.getMerchantStore().getCode()) + product.getSku() + Constants.SLASH;
  }

  private BlobContainerClient container() {
    return cmsManager.getContainerClient();
  }

  public CMSManager getCmsManager() {
    return cmsManager;
  }

  public void setCmsManager(AzureBlobCacheManagerImpl cmsManager) {
    this.cmsManager = cmsManager;
  }

}
