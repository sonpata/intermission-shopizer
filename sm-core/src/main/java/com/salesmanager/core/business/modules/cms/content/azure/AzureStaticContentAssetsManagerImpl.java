package com.salesmanager.core.business.modules.cms.content.azure;

import java.net.URLConnection;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.azure.storage.blob.BlobContainerClient;
import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.modules.cms.content.ContentAssetsManager;
import com.salesmanager.core.business.modules.cms.impl.AzureBlobCacheManagerImpl;
import com.salesmanager.core.business.modules.cms.impl.AzureBlobUtils;
import com.salesmanager.core.business.modules.cms.impl.CMSManager;
import com.salesmanager.core.model.content.FileContentType;
import com.salesmanager.core.model.content.InputContentFile;
import com.salesmanager.core.model.content.OutputContentFile;

/**
 * Static content management with Azure Blob Storage
 */
public class AzureStaticContentAssetsManagerImpl implements ContentAssetsManager {

  private static final long serialVersionUID = 1L;

  private static final Logger LOGGER =
      LoggerFactory.getLogger(AzureStaticContentAssetsManagerImpl.class);

  private AzureBlobCacheManagerImpl cmsManager;

  @Override
  public OutputContentFile getFile(String merchantStoreCode, Optional<String> folderPath,
      FileContentType fileContentType, String contentName) throws ServiceException {
    try {
      return toOutputContentFile(nodePath(merchantStoreCode, fileContentType) + contentName);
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
      for (String blobName : AzureBlobUtils.listFolder(container(),
          nodePath(merchantStoreCode, fileContentType))) {
        if (isKnownType(blobName)) {
          if (fileNames == null) {
            fileNames = new ArrayList<>();
          }
          fileNames.add(getName(blobName));
        }
      }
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
      for (String blobName : AzureBlobUtils.list(container(),
          nodePath(merchantStoreCode, fileContentType))) {
        if (files == null) {
          files = new ArrayList<>();
        }
        if (isKnownType(blobName)) {
          files.add(toOutputContentFile(blobName));
        }
      }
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
      AzureBlobUtils.upload(container(),
          nodePath(merchantStoreCode, inputStaticContentData.getFileContentType())
              + inputStaticContentData.getFileName(),
          inputStaticContentData.getFile(), inputStaticContentData.getMimeType());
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
        addFile(merchantStoreCode, folderPath, inputFile);
      }
    }
  }

  @Override
  public void removeFile(String merchantStoreCode, FileContentType staticContentType,
      String fileName, Optional<String> folderPath) throws ServiceException {
    try {
      AzureBlobUtils.delete(container(),
          nodePath(merchantStoreCode, staticContentType) + fileName);
    } catch (final Exception e) {
      LOGGER.error("Error while removing file", e);
      throw new ServiceException(e);
    }
  }

  @Override
  public void removeFiles(String merchantStoreCode, Optional<String> folderPath)
      throws ServiceException {
    try {
      AzureBlobUtils.deleteFolder(container(), nodePath(merchantStoreCode));
    } catch (final Exception e) {
      LOGGER.error("Error while removing folder", e);
      throw new ServiceException(e);
    }
  }

  @Override
  public void addFolder(String merchantStoreCode, String folderName, Optional<String> folderPath)
      throws ServiceException {
    // folders are not supported
  }

  @Override
  public void removeFolder(String merchantStoreCode, String folderName,
      Optional<String> folderPath) throws ServiceException {
    // folders are not supported
  }

  @Override
  public List<String> listFolders(String merchantStoreCode, Optional<String> path)
      throws ServiceException {
    // folders are not supported
    return null;
  }

  private OutputContentFile toOutputContentFile(String blobName) {
    OutputContentFile file =
        getOutputContentFile(AzureBlobUtils.download(container(), blobName));
    file.setFileName(getName(blobName));
    file.setMimeType(URLConnection.guessContentTypeFromName(blobName));
    return file;
  }

  private boolean isKnownType(String blobName) {
    return StringUtils.isNotBlank(URLConnection.guessContentTypeFromName(blobName));
  }

  private BlobContainerClient container() {
    return cmsManager.getContainerClient();
  }

  @Override
  public CMSManager getCmsManager() {
    return cmsManager;
  }

  public void setCmsManager(AzureBlobCacheManagerImpl cmsManager) {
    this.cmsManager = cmsManager;
  }

}
