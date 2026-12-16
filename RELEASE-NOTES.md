Azure infrastructure and passwordless database

See "Running on Azure" in README.md.

- Bicep templates for all Azure resources (infra), validated on CircleCI
- Azure Database for MySQL with Microsoft Entra login instead of a password
- The Spring profile azure can be used: it was documented, but not registered. It sends email through Azure and does not
  index products


Secrets and cryptography

See "Secrets" in README.md for the variables and the steps an existing installation needs.

- Secrets come from environment variables, the application does not start without SHOPIZER_SECRET_KEY and JWT_SECRET
- Settings in the database are encrypted with AES-256/GCM instead of AES-128/CBC with a fixed IV, existing ones are converted
- The email configuration of a store is encrypted, it was plain text
- No default password for admin@shopizer.com (SHOPIZER_ADMIN_PASSWORD), the old one is replaced
- API tokens need a key of at least 512 bits, existing tokens are invalid
- The actuator only exposes health (without details) and info
- Library updates for known vulnerabilities, jjwt 0.13

Known vulnerabilities that remain:
- Spring Framework 6.2.19 (CVE-2026-47890, CVE-2026-47884, CVE-2026-59281): only fixed in 7.0.9, needs Spring Boot 4.
  The affected server sent event fragments and XsltView are not used here
- Infinispan 9.4 (CVE-2020-25711, CVE-2023-5384): infinispan-tree does not exist in later versions
- OpenSearch 2.2.0 (GHSA-6g3j-p5g6-992f): set by the Shopizer search starter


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



