Azure replaces AWS

See "Moving from AWS to Azure" in README.md for the settings and the steps an existing installation needs.

- Azure Blob Storage replaces AWS S3 (config.cms.method=azure)
- Azure Communication Services Email replaces AWS SES (config.emailSender=azure)
- The mysql profile sends email through Azure by default, it was AWS SES before
- Deleting a product image now also deletes its files in the cloud storage, they stayed in S3


Upgrade to Java 21, Spring Boot 3.5 and Jakarta EE

See "Upgrading from Java 11" in README.md for the steps an existing installation needs.

- Java 21 is required
- H2 databases have to be converted (./backend migrate-db)
- database.properties: new H2 url options and MySQL dialect
- API documentation moved from /v2/api-docs to /v3/api-docs (OpenAPI 3)


Changes in version 3.2.3


Functionality

Enabling ProductPriceApi



