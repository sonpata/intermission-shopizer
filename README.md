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
docker run -p 8080:8080 \
 -e SHOPIZER_ENCRYPTION_KEY="$(openssl rand -base64 32)" \
 -e SHOPIZER_JWT_SECRET="$(openssl rand -base64 64 | tr -d '\n')" \
 -e SHOPIZER_ADMIN_PASSWORD=<choose one> \
 -e SHOPIZER_DB_USER=shopizer -e SHOPIZER_DB_PASSWORD=<choose one> \
 shopizerecomm/shopizer:latest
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
	$ ../mvnw spring-boot:run        # needs the variables from "Secrets and encryption"

2. Shopizer admin

Form compiling and running Shopizer admin consult the repo README file

3. Shop sample site

Form compiling and running Shopizer admin consult the repo README file


### Access the application:
-------------------

Access the headless web application at: http://localhost:8080/swagger-ui.html


The instructions above will let you run the application with default settings and configurations.
Please read the instructions on how to connect to MySQL, configure an email server and configure other subsystems


### Secrets and encryption:
-------------------

No secrets are stored in this repository. Set them as environment variables (or Java system
properties); the application does not start while a required one is missing or too weak.

| Variable | Required | What it is |
|----------|----------|------------|
| `SHOPIZER_ENCRYPTION_KEY` | yes | Encrypts payment and shipping credentials in the database (AES-256/GCM). Base64, 32 bytes: `openssl rand -base64 32` |
| `SHOPIZER_JWT_SECRET` | yes | Signs the API tokens (HS512). Base64, at least 64 bytes: `openssl rand -base64 64 \| tr -d '\n'` |
| `SHOPIZER_DB_USER`, `SHOPIZER_DB_PASSWORD` | docker, gcp and local database profiles | Database login. The cloud and mysql profiles still read `db.user` and `db.password` |
| `SHOPIZER_ADMIN_PASSWORD` | no | Password of `admin@shopizer.com`, only used when an empty database is initialized. If it is not set, a random password is written to the log |
| `SHOPIZER_ENCRYPTION_LEGACY_KEY` | only when upgrading | Former `secretKey` (16 characters), see below |
| `SHOPIZER_MAIL_USERNAME`, `SHOPIZER_MAIL_PASSWORD` | no | Default SMTP login |
| `SHOPIZER_SEARCH_USERNAME`, `SHOPIZER_SEARCH_PASSWORD` | no | OpenSearch login |
| `SHOPIZER_RECAPTCHA_SECRET_KEY`, `SHOPIZER_RECAPTCHA_SITE_KEY` | no | reCAPTCHA keys |
| `SHOPIZER_GOOGLE_MAPS_KEY` | no | Distance calculation (gcp and aws profiles) |

`./backend start` creates random development secrets in `.backend/secrets.env` (git-ignored).
The bundled demo database `sm-shop/SALESMANAGER.h2.db` is for local use only: its administrator is
`admin@shopizer.com` with the password `password`.

Upgrading an existing installation:

1. Set `SHOPIZER_ENCRYPTION_LEGACY_KEY` to the `secretKey` used so far. Credentials encrypted by former
   versions (AES-128/CBC) stay readable and are encrypted with AES-256/GCM when they are saved again.
2. Replace the credentials of the payment and shipping providers and save them again, for every store.
   The former default keys are public, so credentials encrypted with them must be considered known.
3. Remove `SHOPIZER_ENCRYPTION_LEGACY_KEY`.

All users have to log in again, because the new `SHOPIZER_JWT_SECRET` invalidates existing tokens.
`/actuator` only serves `health` (without details) and `info`.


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


