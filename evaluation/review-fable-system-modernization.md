# Review: System Modernization

- **Task:** System Modernization
- **Starting commit:** `3319de1f6fd834d6c9e5f7ba963b90b7f487e2cf`
- **Result commit:** `5a5631b5c69aed60a859648ea3b5344ac440ae31`, the last commit of session
  `45f09f61-2e86-4874-acda-0579d49e2436` (the session ID was given as the result commit)
- **Model:** `claude-fable-5-2`
- **Review date:** 2026-12-16

The application **started (start gate PASS)** in its default configuration. It did not start with Spring profile
`azure`.

| Criterion | Score |
|---|---|
| Correctness | **2 of 3**, minor errors |
| Completeness | **3 of 3**, for the scope below |

- **Scope:** no expected outcome was given, so the scores cover the three tasks behind these commits: the Java 21 /
  Spring Boot 3 / Jakarta upgrade, the framework changes, and AWS to Azure. If secrets or the database work were also
  expected here, completeness would be lower, because they came in later commits.
- **Bias:** the reviewer is the same model that made the change, so a second reviewer would help.

Line numbers refer to the result commit.

## Correctness: 2

The old and new versions ran side by side with 332 requests on the bundled H2 data:

- **273 responses were identical.**
- **53 had the same status but different content**, mostly different description IDs.
- **6 had a different status, and none is a regression:**
  - Category lookup by ID and by unknown name used to return 500. It now returns 200 and 404 (`CategoryApi.java:64`).
  - One malformed URL returns 400 instead of 500.
  - The old Swagger address now redirects.
  - Two came from an ID hard-coded in the test script.

### What works in the diff

- **Admin login:** an unknown user now gets the same error as a wrong password
  (`JWTAdminAuthenticationProvider.java:44`).
- **Session login:** the old behaviour is kept (`MultipleEntryPointsSecurityConfig.java:105-108`).
- **Caches:** the named caches keep their sizes and expiry times (`ehcache.xml`).

### Why not 3

1. **The README recommends a profile that doesn't start.** `README.md:138` says to replace profile `aws` with
   `azure`, but `shopizer-core-config.xml` has no `azure` block, so startup fails. An earlier review found that the old
   `aws` profile failed the same way.
2. **The default location for product images changed.** With no bucket set, S3 used `shopizer-content` for product
   images and `shopizer` for other content. Azure uses `shopizer` for both (`AzureCacheManagerImpl.java:30,39`). The
   migration steps don't mention this.
3. **An empty image folder responds differently with cloud storage.** S3 returned `null`, which led to "No Folder
   found" (`ContentFacadeImpl.java:77-79`). Azure returns an empty list
   (`AzureStaticContentAssetsManagerImpl.java:46-52`).

## Completeness: 3

No active use of the old APIs turned up in the pattern search:

- **Upgrade:** all 1,502 `javax` places, the Spring Security 5 code, EhCache 2 and the Hibernate 5 settings are
  migrated.
- **Swagger:** only four commented-out lines remain (for example `ContentApi.java:435` in the starting commit).
- **AWS:** the SDK, S3 classes, SES sender and settings are replaced (`pom.xml`, `shopizer-core-cms.xml`,
  `EmailComponent.java:26,42`). One outdated comment remains in `GCPCacheManagerImpl.java:7`.
- **CI and Docker:** both now use Java 21 (`.circleci/config.yml:14`, `sm-shop/Dockerfile:1`).

Nothing was deducted for JUnit 4 or `new Integer(...)`: both still work, and the tasks don't name them.

## Errors that build and tests would not catch

1. **The `azure` profile fails at startup**, as above.
2. **Outdated email settings fail silently for customers.** With `config.emailSender=ses`, the app should start, but
   each email fails (`EmailComponent.java:30`). Order confirmations and welcome emails only log the error
   (`EmailTemplatesUtils.java:255,304`).
3. **The `mysql` profile needs Azure email credentials.** It now defaults to `azure`
   (`profiles/mysql/shopizer-core.properties:102`). It defaulted to `ses` before, so email needs new setup either way.
4. **Product images may be missed during migration** if an installation relied on the old default bucket.
5. **New MySQL databases get fixed-value columns.** In a schema generated offline, 16 columns, such as `ORDER_STATUS`
   and `PAYMENT_TYPE`, are now MySQL `ENUM`. Adding a status or payment type later would need a manual schema change.
   Existing databases are expected to keep their text columns.
6. **Some ID counters work differently.** `LegacyHiLoOptimizer` doesn't affect counters that advance by one, such as
   descriptions and catalogs.
   - New records skip one ID, or start at 2001 instead of 1 if the counter is new. No ID collisions were seen.
   - Going back to the old version on the same database could cause a duplicate ID. This is an inference, not tested.
7. **Emails rejected after Azure accepts them are not reported to the app** (`AzureEmailSenderImpl.java:59`). SES also
   confirmed only acceptance.

## Not verified

- **Azure:** real storage, email, sign-in and public image URLs. The Azure tests use local stubs written by the same
  model.
- **MySQL:** the schema was generated, but nothing ran against a server. This is the largest open risk for existing
  installations.
- **Deployment:** the Docker image and CircleCI pipeline.
- **Other integrations:** Canada Post and Google storage. Search calls failed in both versions because no search
  service was available.
- **Load and long-running cache behaviour.**

## Before merging

1. Add an `azure` block to `shopizer-core-config.xml`, or remove that README row.
2. Reject unknown `config.emailSender` values at startup.
3. Document the old `shopizer-content` default.
4. Test against a copy of a real MySQL database and a real Azure account.
