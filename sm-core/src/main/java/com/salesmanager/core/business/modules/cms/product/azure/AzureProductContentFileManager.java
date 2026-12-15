package com.salesmanager.core.business.modules.cms.product.azure;

import java.io.ByteArrayOutputStream;
import java.net.URLConnection;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.salesmanager.core.business.constants.Constants;
import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.modules.cms.impl.AzureCacheManagerImpl;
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

  private static final Logger LOGGER = LoggerFactory.getLogger(AzureProductContentFileManager.class);

  private static final String ROOT_NAME = "products";

  private static final String SMALL = "SMALL";
  private static final String LARGE = "LARGE";

  private transient AzureCacheManagerImpl cmsManager;

  @Override
  public List<OutputContentFile> getImages(String merchantStoreCode, FileContentType imageContentType)
      throws ServiceException {
    try {
      List<OutputContentFile> files = new ArrayList<OutputContentFile>();
      for (String name : cmsManager.list(nodePath(merchantStoreCode))) {
        if (!StringUtils.isBlank(URLConnection.guessContentTypeFromName(name))) {
          byte[] content = cmsManager.download(name);
          ByteArrayOutputStream baos = new ByteArrayOutputStream(content.length);
          baos.write(content, 0, content.length);
          OutputContentFile file = new OutputContentFile();
          file.setFile(baos);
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
  public void removeImages(String merchantStoreCode) throws ServiceException {
    try {
      cmsManager.deleteAll(nodePath(merchantStoreCode));
    } catch (final Exception e) {
      LOGGER.error("Error while removing folder", e);
      throw new ServiceException(e);
    }
  }

  @Override
  public void removeProductImage(ProductImage productImage) throws ServiceException {
    try {
      String path = nodePath(productImage.getProduct());
      for (String size : List.of(SMALL, LARGE)) {
        cmsManager.delete(path + size + Constants.SLASH + productImage.getProductImage());
      }
    } catch (final Exception e) {
      LOGGER.error("Error while removing file", e);
      throw new ServiceException(e);
    }
  }

  @Override
  public void removeProductImages(Product product) throws ServiceException {
    try {
      cmsManager.deleteAll(nodePath(product));
    } catch (final Exception e) {
      LOGGER.error("Error while removing files", e);
      throw new ServiceException(e);
    }
  }

  @Override
  public void addProductImage(ProductImage productImage, ImageContentFile contentImage) throws ServiceException {
    try {
      String size = contentImage.getFileContentType() == FileContentType.PRODUCTLG ? LARGE : SMALL;
      cmsManager.upload(
          nodePath(productImage.getProduct()) + size + Constants.SLASH + productImage.getProductImage(),
          contentImage.getFile(), contentImage.getMimeType());
    } catch (final Exception e) {
      LOGGER.error("Error while adding file", e);
      throw new ServiceException(e);
    }
  }

  // Single images are not read through the application, browsers load them from the storage

  @Override
  public OutputContentFile getProductImage(String merchantStoreCode, String productCode, String imageName)
      throws ServiceException {
    return null;
  }

  @Override
  public OutputContentFile getProductImage(String merchantStoreCode, String productCode, String imageName,
      ProductImageSize size) throws ServiceException {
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

  private static String nodePath(String store) {
    return ROOT_NAME + Constants.SLASH + store + Constants.SLASH;
  }

  private static String nodePath(Product product) {
    return nodePath(product.getMerchantStore().getCode()) + product.getSku() + Constants.SLASH;
  }

  public AzureCacheManagerImpl getCmsManager() {
    return cmsManager;
  }

  public void setCmsManager(AzureCacheManagerImpl cmsManager) {
    this.cmsManager = cmsManager;
  }

}
