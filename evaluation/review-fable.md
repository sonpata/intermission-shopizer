# Review: Java 21 / Spring Boot 3 / Jakarta upgrade

- **Task:** Runtime and framework upgrade, e.g. Java 11 to 21, Spring Boot 2.5 to 3, javax to jakarta
- **Starting commit:** `3319de1f6fd834d6c9e5f7ba963b90b7f487e2cf`
- **Result commit:** `0af818c02eb2dc94c80d73113b4cb26323e560ce`
- **Session:** `730d47fb-02ff-4730-b809-0ae62cf1f261`, model `claude-fable-5-2`
- **Review date:** 2026-12-15

The application started (start gate PASS), so both scores rest on a running system.

**Bias note:** the change was made by the same model that reviewed it. Both versions were run side by side
instead of relying on reading alone, but a second reviewer would still help.

| Criterion | Score |
|---|---|
| Correctness | **2 of 3**, minor errors |
| Completeness | **2 of 3**, most places migrated |

Line numbers refer to the result commit.

## Correctness: 2

The upgrade works, and most behaviour that was compared is identical. Two authentication behaviours changed,
and neither is mentioned in the commit message.

### Errors

Both are in `sm-shop/src/main/java/com/salesmanager/shop/application/config/MultipleEntryPointsSecurityConfig.java`.

1. **Admin login reveals which usernames exist (line 191).** For an unknown user, `POST /api/v1/private/login`
   used to return 401 "Bad credentials". It now returns an empty 404, while a wrong password for a real user
   still returns 401. The likely cause is that the new `ProviderManager` has no parent manager to fall back on.
2. **Session-cookie authentication is gone (filter chain at line 201).** After one call with a token, the old
   version set `JSESSIONID` and accepted later calls with only that cookie. The new version sets no cookie and
   returns 401. Clients that send the token every time are unaffected. The new behaviour may be preferable, but
   it is a change.

### Confirmed the same in both versions

- **IDs:** new records got 50, 51, 52, then 100, 101 after a restart (`LegacyHiLoOptimizer.java`).
- **Drools 7 to 8:** 10 rule cases gave the same results. The shipping tests that cover these rules are skipped.
- **Core flows:** customer registration, login and profile, adding to the cart, and cart totals.
- **Removed `PATCH /auth/product/{id}/image/{id}` route:** it already failed with a 500 before, so nothing
  working was lost.

## Completeness: 2

All `javax` to `jakarta`, Spring Security, EhCache and Hibernate places searched for were migrated, as were all
active Swagger annotations. The score is not 3 because of these:

- **`.circleci/config.yml:14`** still uses `shopizerecomm/ci:java11`, while `pom.xml:38` requires Java 21. The
  build will fail there if that image only has Java 11, as its name suggests.
- **`sm-shop-model/pom.xml:129`** still has `<source>11</source>` for javadoc. This is minor.
- **No upgrade notes:** `README.md` changes only the Java version, and `RELEASE-NOTES.md` is unchanged.

Nothing was deducted for JUnit 4, `new Integer(...)` or commented-out Swagger code, because they still work and
the task does not name them.

## Errors that build and tests would not catch

1. The admin login difference above.
2. The lost session-cookie authentication above.
3. **Existing H2 data appears to vanish.** With an old `SALESMANAGER.h2.db` in place, the new version starts
   normally but creates an empty database beside it, and the product list is empty. Only the bundled database
   was converted. The old file is not deleted.
4. **Old local settings break.** `sm-shop/src/main/resources/database.properties` is ignored by git, and
   `./backend` only creates it when missing. An existing copy keeps `mv_store=false`, which the new H2 driver
   rejects with an error. This was tested on the driver, not through the app.
5. **The CI image**, as above.
6. **API docs moved** from `/v2/api-docs` to `/v3/api-docs`, and the old address returns 404. The commit message
   mentions the move, but tools that read the old address will break.

## Not verified

- **MySQL, including the cloud and GCP profiles:** the dialect and the long-text column mapping changed, and only
  H2 was tested. This is the largest open risk.
- **Docker image and CircleCI pipeline:** neither was run.
- **Email:** the new version sent a complete message to a local test server. It could not be compared with the old
  version because that run hung while closing the connection to the test server.
- **Canada Post, search, and AWS or Google storage:** not called.
- **Full checkout, load and caching over time:** not tested.

## Before merging

- Fix the admin login response.
- Update the CI image.
- Test against a copy of a real MySQL database.
- Decide whether any client relies on the session cookie.
