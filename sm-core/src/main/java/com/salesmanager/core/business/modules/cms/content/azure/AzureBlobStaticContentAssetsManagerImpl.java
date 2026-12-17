package com.salesmanager.core.business.modules.cms.content.azure;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLConnection;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.azure.storage.blob.BlobClient;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.models.BlobHttpHeaders;
import com.azure.storage.blob.models.BlobItem;
import com.azure.storage.blob.models.ListBlobsOptions;
import com.azure.storage.blob.options.BlobParallelUploadOptions;
import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.modules.cms.content.ContentAssetsManager;
import com.salesmanager.core.business.modules.cms.impl.AzureBlobCacheManagerImpl;
import com.salesmanager.core.model.content.FileContentType;
import com.salesmanager.core.model.content.InputContentFile;
import com.salesmanager.core.model.content.OutputContentFile;

/**
 * Static content management with Azure Blob Storage.
 *
 * Blobs are stored under the same node paths used by the other CMS
 * implementations, with the configured container playing the role of the
 * bucket.
 */
public class AzureBlobStaticContentAssetsManagerImpl implements ContentAssetsManager {

  private static final long serialVersionUID = 1L;

  private static final Logger LOGGER =
      LoggerFactory.getLogger(AzureBlobStaticContentAssetsManagerImpl.class);

  private AzureBlobCacheManagerImpl cmsManager;

  @Override
  public OutputContentFile getFile(String merchantStoreCode, Optional<String> folderPath,
      FileContentType fileContentType, String contentName) throws ServiceException {
    try {
      BlobClient blob = container()
          .getBlobClient(nodePath(merchantStoreCode, fileContentType) + contentName);
      LOGGER.info("Content getFile");
      return getOutputContentFile(blob.downloadContent().toBytes());
    } catch (final Exception e) {
      LOGGER.error("Error while getting file", e);
      throw new ServiceException(e);
    }
  }

  @Override
  public List<String> getFileNames(String merchantStoreCode, Optional<String> folderPath,
      FileContentType fileContentType) throws ServiceException {
    try {
      List<String> fileNames = null;
      for (BlobItem item : listBlobs(nodePath(merchantStoreCode, fileContentType))) {
        if (isInsideSubFolder(item.getName())) {
          continue;
        }
        if (fileNames == null) {
          fileNames = new ArrayList<String>();
        }
        String mimetype = URLConnection.guessContentTypeFromName(item.getName());
        if (!StringUtils.isBlank(mimetype)) {
          fileNames.add(getName(item.getName()));
        }
      }

      LOGGER.info("Content get file names");
      return fileNames;
    } catch (final Exception e) {
      LOGGER.error("Error while getting file names", e);
      throw new ServiceException(e);
    }
  }

  @Override
  public List<OutputContentFile> getFiles(String merchantStoreCode, Optional<String> folderPath,
      FileContentType fileContentType) throws ServiceException {
    try {
      List<OutputContentFile> files = null;
      for (BlobItem item : listBlobs(nodePath(merchantStoreCode, fileContentType))) {
        if (files == null) {
          files = new ArrayList<OutputContentFile>();
        }
        String mimetype = URLConnection.guessContentTypeFromName(item.getName());
        if (!StringUtils.isBlank(mimetype)) {
          files.add(getOutputContentFile(
              container().getBlobClient(item.getName()).downloadContent().toBytes()));
        }
      }

      LOGGER.info("Content getFiles");
      return files;
    } catch (final Exception e) {
      LOGGER.error("Error while getting files", e);
      throw new ServiceException(e);
    }
  }

  @Override
  public void addFile(String merchantStoreCode, Optional<String> folderPath,
      InputContentFile inputStaticContentData) throws ServiceException {
    try {
      String nodePath = nodePath(merchantStoreCode, inputStaticContentData.getFileContentType());
      BlobHttpHeaders headers =
          new BlobHttpHeaders().setContentType(inputStaticContentData.getMimeType());
      upload(nodePath + inputStaticContentData.getFileName(), inputStaticContentData.getFile(),
          headers);

      LOGGER.info("Content add file");
    } catch (final Exception e) {
      LOGGER.error("Error while adding file", e);
      throw new ServiceException(e);
    }
  }

  @Override
  public void addFiles(String merchantStoreCode, Optional<String> folderPath,
      List<InputContentFile> inputStaticContentDataList) throws ServiceException {
    if (CollectionUtils.isNotEmpty(inputStaticContentDataList)) {
      for (InputContentFile inputFile : inputStaticContentDataList) {
        this.addFile(merchantStoreCode, folderPath, inputFile);
      }
    }
  }

  @Override
  public void removeFile(String merchantStoreCode, FileContentType staticContentType,
      String fileName, Optional<String> folderPath) throws ServiceException {
    try {
      container().getBlobClient(nodePath(merchantStoreCode, staticContentType) + fileName)
          .deleteIfExists();

      LOGGER.info("Remove file");
    } catch (final Exception e) {
      LOGGER.error("Error while removing file", e);
      throw new ServiceException(e);
    }
  }

  /**
   * Deletes every blob under the store's node path. Azure has no folder objects, so the prefix
   * is the folder.
   */
  @Override
  public void removeFiles(String merchantStoreCode, Optional<String> folderPath)
      throws ServiceException {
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
  public void addFolder(String merchantStoreCode, String folderName, Optional<String> folderPath)
      throws ServiceException {
    // Azure Blob Storage has no folder objects; folders exist implicitly through blob names.
  }

  @Override
  public void removeFolder(String merchantStoreCode, String folderName, Optional<String> folderPath)
      throws ServiceException {
    // Folders are implicit in Azure Blob Storage; nothing to remove.
  }

  @Override
  public List<String> listFolders(String merchantStoreCode, Optional<String> path)
      throws ServiceException {
    return null;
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

  public AzureBlobCacheManagerImpl getCmsManager() {
    return cmsManager;
  }

  public void setCmsManager(AzureBlobCacheManagerImpl cmsManager) {
    this.cmsManager = cmsManager;
  }
}
