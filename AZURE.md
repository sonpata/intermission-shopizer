# Azure integration

Shopizer can store CMS files in Azure Blob Storage and send email through Azure Communication
Services Email. These replace the former AWS S3 and SES integrations.

## Blob Storage

Create a container that allows anonymous read access to blobs (browsers load files directly from
it, and the storage account must permit public access):

```sh
az storage account update -n <account> -g <group> --allow-blob-public-access true
az storage container create --account-name <account> -n <container> --public-access blob --auth-mode login
```

```properties
config.cms.method=azure
config.cms.contentUrl=https://<account>.blob.core.windows.net/<container>
config.cms.azure.container=<container>
# one of the two
config.cms.azure.endpoint=https://<account>.blob.core.windows.net
config.cms.azure.connectionString=
```

With `endpoint`, authentication uses `DefaultAzureCredential` (managed identity, environment
variables or Azure CLI login). The identity needs the `Storage Blob Data Contributor` role.

As with S3, where every object was uploaded public-read, **all files in the container are publicly
readable, including product downloads**.

## Email

```properties
config.emailSender=azure
# one of the two
config.emailSender.azure.endpoint=https://<resource>.communication.azure.com
config.emailSender.azure.connectionString=
```

The sender address (the store's email address) must be a MailFrom address on a domain that is
verified and connected to the Communication Services resource.

## Moving from AWS

| Before | After |
| --- | --- |
| `config.cms.method=aws` | `config.cms.method=azure` |
| `config.cms.aws.bucket`, `config.cms.aws.region` | `config.cms.azure.*` |
| `config.emailSender=ses` | `config.emailSender=azure` |
| `config.emailSender.region` | `config.emailSender.azure.*` |
| Spring / properties profile `aws` | `azure` |
| `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` | managed identity or connection string |

Blob names are identical to the former S3 keys, so existing files can be copied unchanged, for
example with [AzCopy](https://learn.microsoft.com/azure/storage/common/storage-use-azcopy-s3):

```sh
azcopy copy 'https://s3.<region>.amazonaws.com/<bucket>/*' \
  'https://<account>.blob.core.windows.net/<container>' --recursive
```

Check the content types after copying. Resized product images were uploaded to S3 without an
explicit one.

## Tests

`AzureBlobStorageTest` is skipped unless `AZURE_STORAGE_TEST_CONNECTION_STRING` points to
[Azurite](https://learn.microsoft.com/azure/storage/common/storage-use-azurite) or a throwaway
storage account.
