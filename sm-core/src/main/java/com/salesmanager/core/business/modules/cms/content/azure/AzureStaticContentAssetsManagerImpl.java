package com.salesmanager.core.business.modules.cms.content.azure;

import java.net.URLConnection;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.modules.cms.content.ContentAssetsManager;
import com.salesmanager.core.business.modules.cms.impl.AzureCacheManagerImpl;
import com.salesmanager.core.model.content.FileContentType;
import com.salesmanager.core.model.content.InputContentFile;
import com.salesmanager.core.model.content.OutputContentFile;

/**
 * Static content management with Azure Blob Storage
 */
public class AzureStaticContentAssetsManagerImpl implements ContentAssetsManager {

	private static final long serialVersionUID = 1L;

	private static final Logger LOGGER = LoggerFactory.getLogger(AzureStaticContentAssetsManagerImpl.class);

	private transient AzureCacheManagerImpl cmsManager;

	@Override
	public OutputContentFile getFile(String merchantStoreCode, Optional<String> folderPath, FileContentType fileContentType, String contentName)
			throws ServiceException {
		try {
			return getOutputContentFile(cmsManager.download(nodePath(merchantStoreCode, fileContentType) + contentName));
		} catch (final Exception e) {
			LOGGER.error("Error while getting file", e);
			throw new ServiceException(e);
		}
	}

	@Override
	public List<String> getFileNames(String merchantStoreCode, Optional<String> folderPath, FileContentType fileContentType)
			throws ServiceException {
		try {
			List<String> fileNames = new ArrayList<String>();
			for (String name : cmsManager.list(nodePath(merchantStoreCode, fileContentType))) {
				if (!isInsideSubFolder(name) && hasMimeType(name)) {
					fileNames.add(getName(name));
				}
			}
			return fileNames;
		} catch (final Exception e) {
			LOGGER.error("Error while getting file names", e);
			throw new ServiceException(e);
		}
	}

	@Override
	public List<OutputContentFile> getFiles(String merchantStoreCode, Optional<String> folderPath, FileContentType fileContentType)
			throws ServiceException {
		try {
			List<OutputContentFile> files = new ArrayList<OutputContentFile>();
			for (String name : cmsManager.list(nodePath(merchantStoreCode, fileContentType))) {
				if (hasMimeType(name)) {
					files.add(getOutputContentFile(cmsManager.download(name)));
				}
			}
			return files;
		} catch (final Exception e) {
			LOGGER.error("Error while getting files", e);
			throw new ServiceException(e);
		}
	}

	@Override
	public void addFile(String merchantStoreCode, Optional<String> folderPath, InputContentFile inputStaticContentData) throws ServiceException {
		try {
			cmsManager.upload(
					nodePath(merchantStoreCode, inputStaticContentData.getFileContentType()) + inputStaticContentData.getFileName(),
					inputStaticContentData.getFile(), inputStaticContentData.getMimeType());
		} catch (final Exception e) {
			LOGGER.error("Error while adding file", e);
			throw new ServiceException(e);
		}
	}

	@Override
	public void addFiles(String merchantStoreCode, Optional<String> folderPath, List<InputContentFile> inputStaticContentDataList)
			throws ServiceException {
		if (CollectionUtils.isNotEmpty(inputStaticContentDataList)) {
			for (InputContentFile inputFile : inputStaticContentDataList) {
				this.addFile(merchantStoreCode, folderPath, inputFile);
			}
		}
	}

	@Override
	public void removeFile(String merchantStoreCode, FileContentType staticContentType, String fileName, Optional<String> folderPath)
			throws ServiceException {
		try {
			cmsManager.delete(nodePath(merchantStoreCode, staticContentType) + fileName);
		} catch (final Exception e) {
			LOGGER.error("Error while removing file", e);
			throw new ServiceException(e);
		}
	}

	@Override
	public void removeFiles(String merchantStoreCode, Optional<String> folderPath) throws ServiceException {
		try {
			cmsManager.deleteAll(nodePath(merchantStoreCode));
		} catch (final Exception e) {
			LOGGER.error("Error while removing folder", e);
			throw new ServiceException(e);
		}
	}

	private static boolean hasMimeType(String name) {
		return !StringUtils.isBlank(URLConnection.guessContentTypeFromName(name));
	}

	@Override
	public AzureCacheManagerImpl getCmsManager() {
		return cmsManager;
	}

	public void setCmsManager(AzureCacheManagerImpl cmsManager) {
		this.cmsManager = cmsManager;
	}

	// folders are not supported, same as for the other cloud storages

	@Override
	public void addFolder(String merchantStoreCode, String folderName, Optional<String> folderPath) throws ServiceException {
	}

	@Override
	public void removeFolder(String merchantStoreCode, String folderName, Optional<String> folderPath) throws ServiceException {
	}

	@Override
	public List<String> listFolders(String merchantStoreCode, Optional<String> path) throws ServiceException {
		return null;
	}

}
