# Backend deployment checklist

Set these environment variables before deploying:

- `DB_USERNAME` and `DB_PASSWORD`
- `CORS_ALLOWED_ORIGINS` (comma-separated HTTPS frontend origins)
- `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, and `MAIL_PASSWORD`
- `HIBERNATE_DDL_AUTO=validate`

Optional authentication settings use ISO-8601 durations:

- `AUTH_TOKEN_TTL` (default `PT24H`)
- `VERIFICATION_CODE_TTL` (default `PT10M`)
- `LOGIN_LOCK_DURATION` (default `PT15M`)

Keep `LOG_VERIFICATION_CODE=false` outside local development. Terminate TLS at the
platform or reverse proxy so bearer tokens and demo checkout data are never sent
over plain HTTP.

This project does not yet use a migration tool. Apply the entity schema changes to
the production database before starting with `HIBERNATE_DDL_AUTO=validate`.
