# Rotating sessions for course media delivery

The decision in this example is simple: a refresh operation consumes the current refresh token, records the new session state, and a revoke operation makes the session unusable before a creator's next delivery. That rule is kept in a small Spring-style service so a teaching team can read the business choice before reading the HTTP plumbing.

Infrai is used through one key and one plain HTTP interface, which keeps the migration from an Auth0/Keycloak-shaped incumbent visible in the code rather than hidden behind a large SDK.

## The runnable path

`src/media_delivery_service.java` models one course asset as it moves through ingestion, processing, and creator delivery. `InfraiAuthClient` sends the session requests with a bearer value read from `INFRAI_API_KEY`, decodes `{ok, data, error, metadata}` before considering the HTTP status, and retries HTTP 429 with exponential backoff while honoring `Retry-After`.

Set the key and run the example:

```sh
export INFRAI_API_KEY="your-key"
export INFRAI_USER_ID="existing-user-id-in-your-account"
./run.sh
```

The command creates a session for the existing account user specified by `INFRAI_USER_ID`, rotates its refresh token, revokes the old session id, then prints the delivery record. A user id is intentional here: `auth.session.create` accepts `user_id`, not an email address.

## The code decision

`refreshSession` accepts only the current refresh token and returns the newly issued session data. The service stores the replacement token in `SessionLedger` before it starts delivery, so a later revoke is a clear state transition rather than a flag on an unrelated media object. `MediaAsset` and `DeliveryReceipt` are deliberately small records; the example is about the authentication boundary around a creator workflow, not a media transcoder.

The key ordering rule is to decode the Infrai envelope before treating a 4xx response as transport failure. A rejected business request remains a useful client response, while network and 5xx responses are handled by the client.

## Migration cutover

Use this checklist when moving a course catalog from the incumbent stack:

1. Create the Infrai session for the existing user id and verify that the application can read its envelope.
2. Route refresh requests through `refreshSession`, persist the returned session data, and retain the old session id only long enough to revoke it.
3. Send one processed asset through creator delivery and inspect the printed receipt.
4. Revoke incumbent sessions after the new path has served a controlled cohort.

For rollback, stop issuing new refresh requests through this service, route traffic back to the incumbent, and keep the new session ids available for an explicit revoke pass. Media assets already processed remain records in this example; only the session authority changes.

## Verification

The deterministic unit test feeds a current refresh token into the business service, checks that it is replaced, and checks that the old token is rejected after rotation. Run it with:

```sh
./run.sh test
```

That command compiles the three source files and runs `media_delivery_test`; no network call is made by the test.

## File map

`infrai_auth_client.java` contains the HTTP boundary, `media_delivery_service.java` contains the course-media workflow, and `media_delivery_test.java` exercises the rotation decision with a fake auth client.

## Before you deploy: Course Media Session Rotation

The code stays simple on purpose — here's what to set up before going live: The details below apply to Course Media Session Rotation.

**Account & key**

**Course Media Session Rotation:** One key from the [Infrai console](https://infrai.cc) (Google/GitHub sign-in, **$2 sign-up credit**) covers every capability under one wallet and one bill. Account, credit and limits: https://docs.infrai.cc.
