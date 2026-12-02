# Deployment

## Generic Docker staging

The Compose stack is intended for local/staging verification, not direct public exposure. It runs MySQL, the API, and an Nginx frontend reverse proxy; the browser reaches the API through the same origin. MySQL and the backend are not published directly to the host.

1. Copy `.env.example` to `.env`:

```powershell
Copy-Item .env.example .env
```

2. Open `.env` and set unique `MYSQL_PASSWORD` and `MYSQL_ROOT_PASSWORD` values. Compose reads `.env` from this folder, not `.env.example`. If bootstrapping the first Admin, set the bootstrap variables for one startup only.
3. Validate and start the stack:

```powershell
docker compose config
docker compose up --build -d
docker compose ps
```

If Compose stops with `Set MYSQL_PASSWORD in .env` or `Set MYSQL_USER in .env`, that variable is missing or blank in your `.env` file. Open `.env` and fill it in; the error names the exact variable.

Open `http://localhost:8088`. This local stack uses HTTP and non-secure cookies for localhost only. Do not expose it to the Internet. For production, terminate HTTPS at an approved ingress/reverse proxy, run with `SPRING_PROFILES_ACTIVE=prod`, and use a secret manager rather than a checked-in `.env` file. The production profile marks session cookies secure.

The staging and production profiles run Flyway migrations and Hibernate schema validation. `V1__initial_schema.sql` describes a fresh database. Existing non-empty databases are baselined at version 1 and then validated; back up the database and verify the schema before migrating real campus data. Do not use Flyway's clean operation.

The stack persists MySQL data in a named volume. `docker compose down` preserves it; backups are not configured by this project. Set up scheduled encrypted off-host backups and verify restoration before launch.

## Before official campus use

- Choose the official domain, hosting provider, TLS ingress, and IT operator.
- Configure campus email domains and decide who approves student/staff accounts. Domain allowlisting alone does not verify email ownership.
- Approve complaint priorities, escalation/response targets, data-retention periods, privacy notices, and support contacts. Retention is intentionally not automated until the campus provides an approved policy.
- Configure password recovery/email verification or campus SSO; neither is included in the in-app-only staging setup.
- Configure encrypted database backups, restore drills, monitoring, log retention, incident response, and an upgrade/rollback process.
- Run security, load, accessibility, and campus user-acceptance testing against the production-like staging environment.

Staging and production require database credentials and a frontend origin; production also requires an explicit escalation threshold. Keep these values in a deployment secret manager. A successful build or test run is not, by itself, approval to deploy.
