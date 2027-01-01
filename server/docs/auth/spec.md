# Authentication — V1 specification

## Scope

- Several users (family), open sign-up, LAN only (see [network](../network/spec.md)).
- No roles in V1: every user has the same rights over their own files.

## Accounts

- Users log in with their **email**. It is a `UNIQUE NOT NULL` column, not the primary key: the key is a UUID (see [database](../database/spec.md#ids)).
  - Why not the email as primary key: an address can change, and every table referencing the user (files, refresh tokens) would have to follow. The user id also goes into the JWT's `sub`, readable by anyone holding the token: an email there would leak personal data.
- Emails are stored **trimmed and lowercased**: `Alice@example.com` and `alice@example.com` are the same account.
- No "forgot password" in V1: the maintainer resets a forgotten password. Why: a reset link needs outbound email from a LAN-only Pi (SMTP provider, app password, expiring reset tokens), too much for a handful of family users.
- Table name: `users`. `user` is a reserved word in PostgreSQL (`SELECT user;` returns the current role).

## Passwords

- Hashed with **Argon2id** through Spring Security's `Argon2PasswordEncoder`.
- The encoder generates the salt and stores it, with its parameters, inside the encoded string (`$argon2id$v=19$m=…,t=…,p=…$<salt>$<hash>`): a single `password_hash` column, no salt to manage by hand.
- Parameters: **19 MiB of memory (`19456` KiB), 2 iterations, parallelism 1**, with a 16-byte salt and a 32-byte hash. These are the minimum settings recommended by the OWASP Password Storage Cheat Sheet.
  - Why not Spring's `defaultsForSpringSecurity_v5_8()`: it uses 16 MiB, slightly below that recommendation.
  - Cost on the Pi (8 GB of RAM): five simultaneous logins take about 95 MiB, freed once each hash is computed.
  - The parameters can be raised later without breaking existing accounts: each stored hash carries the ones it was computed with.
- Why not SHA-256/SHA-512, even salted: they are built to be fast. A high-end GPU computes around 20 billion SHA-256 per second, enough to try every 8-character alphanumeric password in a few hours. Argon2id has a tunable time cost and a **memory cost** (tens of MB per attempt), which removes the GPU's advantage: from billions of attempts per second down to thousands.
- The salt makes identical passwords produce different hashes and makes precomputed tables (rainbow tables) useless. It does **not** make a weak password strong: an attacker holding the database still tries `Password1!` first against each hash, salt or not.
- Sign-up rule: **at least 12 characters, no composition rule** (no forced uppercase, digit or special character), following ANSSI's recommendation. Why: composition rules produce predictable passwords (`Password1!` meets "upper + lower + digit + special") and push users toward patterns attackers try first; length adds more strength than forced character classes.
- Maximum: **100 characters**. Why: the threat is not a password manager (they generate a few dozen characters) but an attacker sending huge passwords to make the server hash megabytes per request. 100 leaves room for long passphrases.

## Sign-up

- Request body: `email` and `password`, validated by Bean Validation on the DTO (not blank, email format, password length 12 to 100).
- A successful sign-up returns **201 Created with no body**. Why: the client already knows the email it sent and has no use for the id; it goes on to the login.
- An email already in use returns **409 Conflict** with no specific message; each client shows its own text.
  - Why: an email already in use is the only cause of a 409 on this endpoint, so the status is enough. The client words it in the user's language, and the response does not echo an address.
  - This hides nothing from an attacker, who reads the status as easily as a message.
  - Why not a vague 400 to hide that the account exists: a distinct status would reveal it anyway, and a catch-all 400 tells a legitimate user nothing. Revealing that an email has an account is accepted: far less serious than a leaked password, sign-up is LAN only, and major providers (Gmail) do the same.
- **No `SELECT` before the `INSERT`** to check the email. The `users_email_unique` constraint is the only check: the service catches the unique violation and turns it into the 409.
  - Why: a prior `SELECT` adds a round trip and protects nothing. Two concurrent sign-ups both see no row and both insert; only the constraint stops the second one. Without handling that violation, the client would get a 500.
- **The transaction covers the `INSERT` only**, through a `TransactionTemplate`; the password is hashed before it opens. Why: a transaction holds a database connection from start to end, and Argon2id is slow on purpose. With `@Transactional` on the whole method, a few simultaneous sign-ups would take every connection of the pool while using none of them.

## Login

- Request body: `email` and `password`, in a DTO of its own. The email is normalized as at sign-up. The password must not be blank and has the same 100-character maximum, but **no minimum**. Why: raising the sign-up minimum one day must not lock out users who chose their password under the old rule.
- An unknown email and a wrong password both return the same **401**, with the same body.
  - Why, when the sign-up's 409 already reveals that an email is in use: probing through sign-up creates an account for every free address, which leaves traces and can be limited. Keeping the login silent costs little.
- **Same response time in both cases**: when the email is unknown, the received password is still compared with a dummy hash made with the same Argon2id parameters, and the answer is 401 whatever the result. Why: without it, an unknown email would be answered faster (the cost of a hash), and timing the responses would tell which emails have an account.

## Tokens

| Token | Format | Lifetime | Stored server-side |
|---|---|---|---|
| Access | JWT, signed | 15 minutes | No |
| Refresh | Opaque UUID v4 | 30 days | Yes, as a SHA-256 hash |

### Access token (JWT)

- Claims: the user id (`sub`), `iat`, `exp`. Nothing confidential: a JWT is only base64-encoded, anyone holding it can read it. Its safety comes from the signature, which prevents any change.
- Algorithm: **HS256**, one secret that both signs and verifies, through Nimbus JOSE+JWT (the library Spring Security already uses for JWTs).
- Why not a key pair (Ed25519 was the first choice): it separates signing from verifying, which only helps when another service verifies tokens without being allowed to create them. Here the same server does both, so whoever breaks into it gets both keys anyway. To revisit if another service ever has to verify tokens.

### Refresh token

- A UUID v4 generated by `UUID.randomUUID()`, which uses `SecureRandom`: 122 random bits. A non-cryptographic generator (`java.util.Random`) would make tokens predictable.
- Stored as a **SHA-256 hash**: a database leak exposes no usable token. A fast hash is fine here, unlike passwords: a password is chosen by a human and has likely candidates; a 122-bit random value has none, and brute-forcing it takes far longer than the age of the universe even at billions of attempts per second.
- **Rotation**: each refresh returns a new refresh token and invalidates the previous one.
- **Token chain**: every token descending from the same login shares a `chain_id`, generated at login and copied at each rotation (see [`refresh_tokens`](../database/spec.md#refresh_tokens)). Why: revoking must reach the active token of that login and leave the user's other devices alone.
- **Used tokens are kept**, marked with `used_at`. Why: once deleted, a stolen token coming back would look like a made-up one, and the server would not know which chain to revoke.
- **A single `UPDATE` checks the token and marks it as used** (`… SET used_at = now() WHERE token_hash = ? AND used_at IS NULL AND revoked_at IS NULL AND expires_at > now()`): one row changed means the token is accepted, none means it is refused. Why not a `SELECT` first: two simultaneous requests would both read an unused token and both get a new one, even inside a transaction.
- That `UPDATE` and the `INSERT` of the next token share one transaction. Why: if the `INSERT` failed alone, the old token would be spent with nothing to replace it, and the user logged out.
- **Reuse detection**: a refresh token already used must never come back. If it does, two parties hold a copy (the user and a thief) and the server cannot tell which one is legitimate: it **revokes the whole token chain** of that login. Both are logged out; the user logs in again with their password, the thief is locked out.
- **Grace period: 3 seconds.** A token that comes back less than 3 seconds after `used_at` is refused, but the chain is not revoked. Why: two browser tabs share the same cookie and can refresh at the same moment; without it, that would pass for a theft and log the user out. The second tab retries with the cookies the first one received.
  - It never yields a second token, so a thief gains nothing from it except a slightly later detection.
  - Why 3 seconds: no recognized body gives a figure. RFC 9700 requires rotation or sender-constrained tokens for public clients and does not mention a grace period; the OWASP cheat sheets mention one without a duration. Okta defaults to 30 seconds. On a LAN, only near-simultaneous requests need covering, so the period is kept short.
  - Rejected: a browser token sent along with the refresh token to recognize the second tab. It would be stored next to the refresh token, so a thief copying one would often get the other, and thefts would go undetected.

### Logout

- `POST /logout` revokes the refresh token chain of **this device** only.
- `POST /logout/all` ("log out all my devices") revokes every chain of the user. In V1.
- **Both routes are public and take the refresh token.** Why: the access token does not say which chain it belongs to, so the refresh token is needed anyway. Requiring an access token on top would stop nobody, since a refresh token is enough to get one, and a user idle for more than 15 minutes would need a refresh just to log out.
- `/logout` always returns **204 No Content**, even for an unknown, expired or revoked token. Why: the device is already logged out, which is what the user asked for.
- `/logout/all` returns **401** when the token is not valid anymore (unknown, expired, used or revoked). Why: nothing is revoked in that case, and a 204 would let a user whose phone was stolen believe it is logged out. Accepting a dead token would also let anyone finding an old one log the user out everywhere.
- Access tokens already issued stay valid until they expire, 15 minutes at most: the server does not store them.

## Signing key

- **32 random bytes**, generated once per machine with `openssl rand -base64 32`; the development machine and the Pi each have their own.
  - Why random: anyone holding a single token can test candidate secrets offline, with no request to the server. A phrase chosen by a human would eventually be found.
  - Why 32 bytes: the minimum for HS256 (RFC 7518).
  - Why not generated at startup: every restart would invalidate the tokens in use.
- On the Pi, a **Docker Compose secret**, mounted read-only at `/run/secrets/jwt_secret`. It is never in the repo nor in an image; the host-side `secrets/` folder is git-ignored.
- In development, `JWT_SECRET` in `.env`, like the database passwords: `bootRun` runs outside Docker and has no `/run/secrets/`.
- Rejected:
  - the Pi's OS keyring: Ubuntu Server has no graphical session to unlock it at boot, and the container cannot see the host's keyring;
  - `RUN --mount=type=secret`: a build-time secret, gone once the image is built; the key is needed at runtime.
- **Changing the secret** (leak or not): replace it and restart. Every access token becomes invalid at once, but nobody has to log in again: the client gets a `401`, sends its refresh token, which does not depend on this secret, and receives a new access token.
  - No `kid` in the header: it tells which of several keys signed a token, and there is only one. Keeping the old key valid for a while would only save each client one refresh.

## Token storage on clients

| Client | Storage |
|---|---|
| Web | Cookies `HttpOnly`, `Secure`, `SameSite=Lax` |
| Android | Android Keystore |
| Desktop | OS credential store (Secret Service on Linux, Credential Manager on Windows, Keychain on macOS), through the `keyring` crate |

- Environment variables were ruled out for the desktop: an app cannot create one that outlives its process (it would have to write the token in clear in a shell profile), and any process of the user can read them.

## Token transport

The server accepts two transports:

| Transport | Used by | Request | Response |
|---|---|---|---|
| Cookies | Web | Cookies sent by the browser | `Set-Cookie` |
| Header and body | Android, desktop, curl | `Authorization: Bearer <jwt>` (RFC 6750); refresh token in the body | Tokens in the body |

- **Login**: the client states which transport it wants (`cookie` or `body`). No token exists yet, so the server has nothing else to go on. Lying gains nothing: getting tokens takes the password, and an attacker who has it is already in.
- **Refresh**: the response goes back **through the channel the refresh token came in**, whatever the client states. Why: a malicious script in the page (XSS) cannot read the `HttpOnly` cookie, but the browser attaches it by itself. If the client could ask for `body`, the script would call the refresh endpoint and read fresh tokens from the response.
- **Both transports in one request** (a cookie and an `Authorization` header, or a refresh token in a cookie and in the body): `400`, with no side effect. No correct client sends both. Revoking anything would be wrong: the request is not proof of theft (a developer testing with curl can do it), and an access token does not say which refresh chain it belongs to.
- Guessing the client from `User-Agent` was rejected: free text that changes with every browser version, and a wrong guess hands tokens to page scripts.
- The `Authorization` header is not exposed to CSRF: a browser never adds it by itself.

## CSRF

- The browser sends cookies by itself, even on requests triggered by another site.
- `SameSite=Lax` sends the cookie on top-level navigations (`GET` when following a link) but not on cross-site `POST`, `PUT`, `DELETE`.
- **API rule: no `GET` ever changes state.** Without this rule, `Lax` protects nothing.
- Why not `Strict`: the web app and the API share one origin, so `Strict` would not block the app's own calls; it would only make a user following a link to the drive from an e-mail arrive logged out.
- **Spring Security's CSRF filter is disabled.** It is on by default and rejects any `POST` without a CSRF token with a `403`, unaware that this spec relies on `SameSite`. Why disabling is safe:
  - sign-up (and login) happen before any cookie exists: there is nothing for a forged request to ride on;
  - Android, desktop and curl use the `Authorization` header, which a browser never adds by itself;
  - the web client's cookies are covered by `SameSite=Lax` and the no-state-changing-`GET` rule.
  - Keeping CSRF tokens on top would be a second defense against the same attack, at the cost of the React client reading the token and sending it back on every request.

## Login rate limiting

Argon2id protects a leaked database; it does nothing against guessing passwords directly on the login endpoint.

- Counter per **(IP, account) pair**.
- After **3 failures**, wait **3 minutes**; the wait **doubles** on each further failure (3, 6, 12… minutes), capped at **1 day**.
- A successful login resets the counter of that pair.

Why the pair:

| Counter per | Problem |
|---|---|
| Account | An attacker fails on purpose and locks the victim out of their own account. |
| IP | Sign-up is open: an attacker logs into their own account from the same IP to reset the counter, then keeps guessing. |
| (IP, account) | The attacker's successes on their own account do not reset the pair targeting the victim, and the victim, on another IP, is never blocked. |

### Real client IP behind Nginx

Spring Boot sits behind Nginx: without configuration, every request comes from the Nginx container's IP, and rate limiting would block the whole family at once.

- Nginx forwards the client IP (`X-Forwarded-For` / `X-Real-IP`).
- Spring Boot trusts this header **only from the Nginx container**. Otherwise anyone could write any IP in it and escape the limit.

## Open

- Where the rate-limit counters live (memory, lost on restart, or database).
- Limiting simultaneous Argon2id computations: the login rate limit counts failures per (IP, account), so it stops neither a burst of sign-ups nor a burst of logins on many different accounts. 200 at once would need about 3.7 GiB.
- Cookie paths (e.g. the refresh cookie limited to the refresh endpoint).
