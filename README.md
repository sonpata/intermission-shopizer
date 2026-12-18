# Shopizer 3 (for java 17 +) (tested with Java 11, 17)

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
docker run -p 8080:8080 shopizerecomm/shopizer:latest
```
       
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
application in the background (Java 11 required; the bundled Maven wrapper is used):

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

The app listens on http://localhost:8080 once startup finishes (watch `./backend logs`).
Runtime files are kept in `.backend/` (`backend.pid`, `backend.log`), which is git-ignored.

To build and run manually without the script:

	$ ./mvnw clean install
	$ cd sm-shop
	$ ../mvnw spring-boot:run

### Azure Blob Storage and Azure Communication Services Email

Files (product images, static content, downloads) and emails can be handled by Azure
instead of the local defaults. This replaces the former AWS S3 (`aws`) and SES (`ses`) options.

| Property | Purpose |
|----------|---------|
| `config.cms.method=azure` | Store files in Azure Blob Storage |
| `config.cms.azure.container` | Container name, `shopizer` when empty. The container must exist. |
| `config.cms.azure.endpoint` | `https://ACCOUNT.blob.core.windows.net`, needed without connection string |
| `config.cms.contentUrl` | Public URL of the files, `https://ACCOUNT.blob.core.windows.net/CONTAINER` or a CDN in front of it |
| `config.emailSender=azure` | Send emails with Azure Communication Services |
| `config.emailSender.azure.endpoint` | `https://RESOURCE.communication.azure.com`, needed without connection string |
| `config.emailSender.azure.senderAddress` | MailFrom address of a verified domain. When empty, the email address of the store is the sender and must be such an address. |

Credentials come from the environment variables `AZURE_STORAGE_CONNECTION_STRING` and
`AZURE_COMMUNICATION_CONNECTION_STRING`. Without them the endpoint is used with
`DefaultAzureCredential`, e.g. a managed identity having the role *Storage Blob Data Contributor*
and, for emails, a role allowing to send with the Communication Services resource.

Azure has no public access per file as S3 had. To serve files directly from the storage
account, allow public access on the account and the container:

	$ az storage account update -n ACCOUNT -g GROUP --allow-blob-public-access true
	$ az storage container create -n CONTAINER --account-name ACCOUNT --public-access blob

This makes every file of the container readable by anyone who knows its URL.

Blob names are the same as the S3 keys, existing files can be copied as they are:

	$ azcopy copy 'https://s3.REGION.amazonaws.com/BUCKET/*' 'https://ACCOUNT.blob.core.windows.net/CONTAINER' --recursive

To run the Blob Storage tests, start [Azurite](https://github.com/Azure/Azurite) (or use a
storage account) and set `AZURE_STORAGE_TEST_CONNECTION_STRING`; they are skipped otherwise.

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


