# Shopizer 3 (for Java 21)

3.2.7



[![last_version](https://img.shields.io/badge/last_version-v3.2.7-blue.svg?style=flat)](https://github.com/shopizer-ecommerce/shopizer/tree/3.2.7)
[![Official site](https://img.shields.io/website-up-down-green-red/https/shields.io.svg?label=official%20site)](http://www.shopizer.com/)
[![Docker Pulls](https://img.shields.io/docker/pulls/shopizerecomm/shopizer.svg)](https://hub.docker.com/r/shopizerecomm/shopizer)
[![stackoverflow](https://img.shields.io/badge/shopizer-stackoverflow-orange.svg?style=flat)](http://stackoverflow.com/questions/tagged/shopizer)
[![CircleCI](https://circleci.com/gh/shopizer-ecommerce/shopizer.svg?style=svg)](https://circleci.com/gh/shopizer-ecommerce/shopizer)


Java open source e-commerce software

Headless commerce and Rest api for ecommerce

- Catalog
- Shopping cart
- Checkout
- Merchant
- Order
- Customer
- User

Shopizer Headless commerce consists of the following components:


Access the headless api: http://localhost:8080/swagger-ui.html


See the demo: [**New demo on the way 2025]
-------------------
Headless demo Available soon

1.  Run from Docker images:

From the command line:

```
docker run -p 8080:8080 \
 -e SHOPIZER_SECRET_KEY="$(openssl rand -base64 32)" \
 -e JWT_SECRET="$(openssl rand -base64 64 | tr -d '\n')" \
 -e SHOPIZER_ADMIN_PASSWORD="<at least 12 characters>" \
 -e DB_PASSWORD=password \
 shopizerecomm/shopizer:latest
```

`password` is the password of the sample database in the image. Keep the generated values if you keep the data, see
[Secrets](#secrets).
       
2. Run the administration tool

⋅⋅⋅ Requires the java backend to be running

```
docker run \
 -e "APP_BASE_URL=http://localhost:8080/api" \
 -p 82:80 shopizerecomm/shopizer-admin
```


3. Run react shop sample site

⋅⋅⋅ Requires the java backend to be running

```
docker run \
 -e "APP_MERCHANT=DEFAULT"
 -e "APP_BASE_URL=http://localhost:8080"
 -p 80:80 shopizerecomm/shopizer-shop-reactjs
```

API documentation:
-------------------


Get the source code:
-------------------
Clone the repository:
     
	 $ git clone git://github.com/shopizer-ecommerce/shopizer.git
	 

To build the application:
-------------------

1. Shopizer backend

The `backend` script in the repository root builds the project and runs the
application in the background (Java 21 required; the bundled Maven wrapper is used):

	$ ./backend install              # build all modules (mvnw clean install)
	$ ./backend install -DskipTests  # extra arguments are passed to Maven
	$ ./backend start                # start the app in the background
	$ ./backend logs                 # follow the log (Ctrl+C to exit)
	$ ./backend status               # check whether the app is running
	$ ./backend stop                 # stop the app
	$ ./backend restart              # stop, then start
	$ ./backend help                 # list all commands

| Command   | What it does |
|-----------|--------------|
| `install` | Runs `./mvnw clean install` in the root. Extra arguments go to Maven. |
| `start`   | Runs `mvnw spring-boot:run` in `sm-shop` in the background. If `sm-shop/src/main/resources/database.properties` is missing, it is created from the bundled H2 profile. |
| `stop`    | Stops Maven and the application JVM; force-kills after 30 seconds. |
| `restart` | `stop` followed by `start`. |
| `status`  | Reports whether the app is running and its PID. |
| `logs`    | Follows the application log. |
| `migrate-db` | Converts an H2 database from before the Java 21 upgrade, see [Upgrading](#upgrading-from-java-11). |

The app listens on http://localhost:8080 once startup finishes (watch `./backend logs`).
Runtime files are kept in `.backend/` (`backend.pid`, `backend.log`), which is git-ignored.

To build and run manually without the script, set the variables described in [Secrets](#secrets) first:

	$ ./mvnw clean install
	$ cd sm-shop
	$ ../mvnw spring-boot:run

### Secrets

The repository contains no secrets for real use. Set them as environment variables:

| Variable | Use |
|----------|-----|
| `SHOPIZER_SECRET_KEY` | Required. Encrypts the payment, shipping and email settings in the database (AES-256/GCM). 32 random bytes: `openssl rand -base64 32` |
| `JWT_SECRET` | Required. Signs the API tokens (HS512). At least 64 random bytes: `openssl rand -base64 64 \| tr -d '\n'` |
| `SHOPIZER_ADMIN_PASSWORD` | Required for an empty database. Password of `admin@shopizer.com`, at least 12 characters |
| `DB_PASSWORD` | Database password, if `database.properties` comes from the profile `docker`, `local` or `gcp` |
| `SHOPIZER_LEGACY_SECRET_KEY` | Only for the first start after an upgrade, see below |
| `MAIL_USERNAME`, `MAIL_PASSWORD` | SMTP server in `email.properties` |
| `SEARCH_USERNAME`, `SEARCH_PASSWORD` | OpenSearch |
| `RECAPTCHA_SECRET_KEY`, `RECAPTCHA_SITE_KEY` | reCAPTCHA |

`./backend start` creates the required ones for local use in `.backend/secrets.env` (git-ignored). The password of
`admin@shopizer.com` is in that file.

**Keep `SHOPIZER_SECRET_KEY` safe.** Without it, the encrypted settings cannot be read any more.

#### Upgrading an installation with the old keys

1. Back up the database. Older versions cannot read the settings after the upgrade.
2. Set `SHOPIZER_LEGACY_SECRET_KEY` to the previous value of `secretKey` in `shopizer-core.properties`, and set the new
   variables.
3. Start the application. It encrypts the stored settings again and logs every one. Remove
   `SHOPIZER_LEGACY_SECRET_KEY` when there are no errors from `StoredSecretsMigration`.
4. If `admin@shopizer.com` still has the old default password, it is replaced with `SHOPIZER_ADMIN_PASSWORD`. Without
   that variable, a warning is logged.
5. If you used the old default `secretKey`, or kept the email password in the database, treat these credentials as
   exposed and replace them at the payment, shipping and email providers.

All users have to log in again, because tokens signed with the old key are no longer valid. The actuator only exposes
`health` and `info`.

### Upgrading from Java 11

An existing installation needs these steps:

- **H2 database:** H2 2.x does not read `sm-shop/SALESMANAGER.h2.db`. Run `./backend migrate-db` to convert it.
  The previous files are kept as `SALESMANAGER.*.bak`. Without the script the old file is ignored silently.
- **`sm-shop/src/main/resources/database.properties`** (git-ignored, so not updated by a pull):
  - H2: replace `mv_store=false` with `NON_KEYWORDS=VALUE` in `db.jdbcUrl`.
  - MySQL: set `hibernate.dialect=org.hibernate.dialect.MySQLDialect`.
- **API documentation:** the OpenAPI document moved from `/v2/api-docs` to `/v3/api-docs` and has the OpenAPI 3
  format. Update code generators and other tools that read it.

### Moving from AWS to Azure

Azure Blob Storage replaces AWS S3 and Azure Communication Services Email replaces AWS SES. The AWS settings are no
longer read.

| Before | Now |
|--------|-----|
| `config.cms.method=aws` | `config.cms.method=azure` |
| `config.cms.aws.bucket` | `config.cms.azure.container` |
| `config.cms.aws.region` | `config.cms.azure.endpoint`, e.g. `https://<account>.blob.core.windows.net` |
| `config.emailSender=ses` | `config.emailSender=azure` |
| `config.emailSender.region` | `config.emailSender.azure.endpoint`, e.g. `https://<resource>.communication.azure.com` |
| `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` | `AZURE_STORAGE_CONNECTION_STRING`, `AZURE_COMMUNICATION_CONNECTION_STRING` |
| Spring profile `aws` | Spring profile `azure` |

Without a connection string, Shopizer signs in on the endpoint with a managed identity or another source supported by
`DefaultAzureCredential`. For the storage it needs the role "Storage Blob Data Contributor".

- **Container:** create it first, with the public access level "blob". Browsers load images directly from it, and
  Azure has no access level for single files. Everything in it is public to anyone who knows the URL, including
  digital products, as it was with S3.
- **Existing files:** copy the content of the bucket to the container with the same paths, for example with
  [AzCopy](https://learn.microsoft.com/azure/storage/common/storage-use-azcopy-s3), and set `config.cms.contentUrl` to
  `https://<account>.blob.core.windows.net/<container>`.
- **Email:** connect a verified domain to the Azure resource and add the email address of each store as a sender
  address (MailFrom).

### Running on Azure

`infra/main.bicep` creates all resources. The application signs in to the database, storage, email, Key Vault and
container registry with a managed identity, there are no passwords or connection strings for them.

| Resource | Notes |
|----------|-------|
| Azure Database for MySQL 8.4 | Only Microsoft Entra login, only reachable through a private endpoint |
| Storage account | The container is public for reading single files, see [Moving from AWS to Azure](#moving-from-aws-to-azure) |
| Communication Services Email | With a domain from Azure, and optionally your own |
| Key Vault | `SHOPIZER_SECRET_KEY`, `JWT_SECRET` and the first admin password |
| Container Apps, Container Registry, Log Analytics, virtual network | Runs one instance, the caches are not shared between instances |

There is no OpenSearch: with the Spring profile `azure`, products are not indexed and the search finds nothing.

#### First deployment

Needs the Azure CLI with Bicep, the MySQL client (not the one of MariaDB) and the role "Owner" on the resource group,
because the templates assign roles.

	$ ./backend install
	$ az login
	$ az group create --name <group> --location <region>
	$ ADMIN_IP_ADDRESS=<your public IPv4 address> ./infra/deploy.sh <group> <image-tag>

The script creates the resources and secrets, creates the database user, builds the image and starts the application.
You become the administrator of the database. To use a group instead, set `DATABASE_ADMIN_OBJECT_ID` and
`DATABASE_ADMIN_NAME`.

- **Entra lookups by the database:** Microsoft requires that the identity `id-shopizer-mysql` gets the Graph permissions
  `User.Read.All`, `GroupMember.Read.All` and `Application.Read.All`, or the role "Directory Readers". A Privileged Role
  Administrator has to
  [grant them](https://learn.microsoft.com/azure/mysql/flexible-server/how-to-azure-ad), Bicep does not. If the script
  fails at the database user, grant them and run it again.
- **Email:** set the email address of each store to the sender address that the script prints. For your own domain, set
  `emailDomain` and `emailSenders` in `infra/main.bicepparam`, create the DNS records from the output
  `emailDomainVerificationRecords`, verify the domain in the portal, and deploy again with `emailDomainVerified = true`.
- **New version:** run the script again with a new image tag.
- **Existing MySQL database:** set `SHOPIZER_SECRET_KEY` to the key it was used with. Run the steps of `deploy.sh` one by
  one, and import a dump into the database `salesmanager` after step 2, before the application starts for the first time.

#### Changing the templates

	$ ./infra/validate.sh            # format, linter, compiler and snapshots, without an Azure account
	$ ./infra/validate.sh --update   # accept intended changes, review the diff of infra/tests/*.snapshot.json
	$ ./infra/validate.sh <group>    # additionally Azure's own validation and a preview of the changes

CircleCI runs the first one. The last one needs the variables `DATABASE_ADMIN_OBJECT_ID` and `DATABASE_ADMIN_NAME`, and
`CONTAINER_IMAGE` to include the application.

#### Passwordless database login without the templates

Set `SPRING_PROFILES_ACTIVE=azure`, `MYSQL_HOST`, `MYSQL_DATABASE`, `MYSQL_USER`, `AZURE_CLIENT_ID` (of the managed
identity), `AZURE_STORAGE_ENDPOINT`, `AZURE_STORAGE_CONTAINER`, `AZURE_COMMUNICATION_ENDPOINT` and the required
[secrets](#secrets). `infra/create-db-user.sh` creates the database user.

2. Shopizer admin

Form compiling and running Shopizer admin consult the repo README file

3. Shop sample site

Form compiling and running Shopizer admin consult the repo README file


### Access the application:
-------------------

Access the headless web application at: http://localhost:8080/swagger-ui.html


The instructions above will let you run the application with default settings and configurations.
Please read the instructions on how to connect to MySQL, configure an email server and configure other subsystems


### Documentation:
-------------------

Documentation available [<https://shopizer-ecommerce.github.io/documentation/>](http://localhost:8080/swagger-ui/index.html)

ChatOps <https://shopizer.slack.com>  - Join our Slack channel <https://communityinviter.com/apps/shopizer/shopizer>

More information is available on shopizer web site here <http://www.shopizer.com>

### Participation:
-------------------

If you have interest in giving feedback or for participating to Shopizer project in any way
Feel to use the contact form <http://www.shopizer.com/contact.html> and share your email address
so we can send an invite to our Slack channel

### How to Contribute:
-------------------
Fork the repository to your GitHub account

Clone from fork repository
-------------------

       $ git clone https://github.com/yourusername/shopizer.git

Build application according to steps provided above


Create new branch in your repository
-------------------

	   $ git checkout -b branch-name


Push your changes to Shopizer
-------------------

Please open a PR (pull request) in order to have your changes merged to the upstream


