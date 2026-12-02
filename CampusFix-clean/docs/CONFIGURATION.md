# Configuration

## Database setup

Create the database before starting the backend:

```sql
CREATE DATABASE campusfix_db;
```

Configure the connection with environment variables; do not put real credentials in source files. For local PowerShell use:

```powershell
$env:CAMPUSFIX_DB_URL = "jdbc:mysql://localhost:3306/campusfix_db"
$env:CAMPUSFIX_DB_USERNAME = "root"
$env:CAMPUSFIX_DB_PASSWORD = "<your local MySQL password>"
$env:CAMPUSFIX_FRONTEND_ORIGIN = "http://localhost:5173"
```

The application uses port `8080`. The local profile uses Hibernate `update`; staging and production use Flyway migrations followed by Hibernate `validate`.
Passwords must be 12-72 characters. The local profile allows all email domains for development only.

## Environment variables

All settings are supplied through environment variables (see `.env.example`). Never commit a real `.env`.

| Variable | Purpose | Default |
|---|---|---|
| `CAMPUSFIX_DB_URL` | JDBC URL of the MySQL database | `jdbc:mysql://localhost:3306/campusfix_db` (local only) |
| `CAMPUSFIX_DB_USERNAME` / `CAMPUSFIX_DB_PASSWORD` | Database credentials | none in staging/production |
| `CAMPUSFIX_FRONTEND_ORIGIN` | Allowed browser origin (CORS) | `http://localhost:5173` locally |
| `CAMPUSFIX_PUBLIC_REGISTRATION_ENABLED` | Allow public Student sign-up | `true` locally, `false` in staging/production |
| `CAMPUSFIX_REGISTRATION_ALLOWED_DOMAINS` | Comma-separated email domain allowlist | any domain locally, empty (reject all) elsewhere |
| `CAMPUSFIX_COOKIE_SECURE` | Mark session cookies secure (needs HTTPS) | `false` locally, always `true` in production |
| `CAMPUSFIX_COOKIE_SAME_SITE` | Session cookie SameSite policy | `lax` |
| `CAMPUSFIX_ESCALATION_HOURS` | Hours before an overdue high-priority complaint escalates | `24` (must be set explicitly in production) |
| `CAMPUSFIX_AUTO_ASSIGN_ENABLED` | Automatically assign routed complaints to maintenance staff | `true` |
| `CAMPUSFIX_AUTO_ASSIGN_MAX_ACTIVE_TASKS` | Open tasks per staff member before normal-priority work is held back | `10` |
| `CAMPUSFIX_AUTO_ASSIGN_SWEEP_MS` | How often the backlog sweep runs, in milliseconds | `300000` (5 minutes) |
| `CAMPUSFIX_BOOTSTRAP_ADMIN_*` | One-time creation of the first Admin | disabled |
| `CAMPUSFIX_ADMIN_PASSWORD_RESET_*` | One-time Admin password recovery | disabled |
| `VITE_API_BASE_URL` | API base URL baked into the frontend build | `/api` |

## Initial Admin account

Public registration cannot create Admin or maintenance accounts. To create the first Admin, supply these environment variables for one startup:

```powershell
$env:CAMPUSFIX_BOOTSTRAP_ADMIN_ENABLED = "true"
$env:CAMPUSFIX_BOOTSTRAP_ADMIN_EMAIL = "admin@example.edu"
$env:CAMPUSFIX_BOOTSTRAP_ADMIN_PASSWORD = "<unique password of 12-72 characters>"
$env:CAMPUSFIX_BOOTSTRAP_ADMIN_NAME = "CampusFix Admin"
```

Admin bootstrap is disabled by default and the application has no built-in bootstrap credentials. Start the backend with the variables set: the bootstrap creates an Admin only when no Admin account exists, hashes the password with BCrypt, and refuses to promote an existing non-admin account. After the first Admin is created, unset the bootstrap variables. Never commit the bootstrap password.

## Account onboarding

Public registration is controlled by `CAMPUSFIX_PUBLIC_REGISTRATION_ENABLED` and `CAMPUSFIX_REGISTRATION_ALLOWED_DOMAINS`. Local development defaults to enabled with any domain. Staging and production default to disabled. Public sign-up creates Student accounts only. If enabled, configure a comma-separated exact domain allowlist; an empty allowlist rejects sign-ups. A domain allowlist does not prove that the user owns the address.

An authenticated Admin can provision student and staff accounts through the Campus Directory panel or `POST /api/admin/users`. Maintenance accounts are provisioned separately through `POST /api/users/maintenance`, with a required department. Admin and maintenance roles cannot be created through public registration. Use a unique initial password and share it through an approved secure channel.

For recovery of an existing Admin account, a one-time startup reset can be explicitly enabled with `CAMPUSFIX_ADMIN_PASSWORD_RESET_ENABLED=true`, the exact Admin email, and a new 12-72 character password in environment variables. It refuses to modify non-Admin or inactive accounts. Disable the flag and remove the reset secret immediately after the successful startup; leaving it enabled can reset the password again on a later restart.

Email verification and student/staff forgotten-password recovery are not configured because this setup uses in-app notifications only. Before public campus launch, choose and implement an approved account verification and recovery process.

On startup, the application ensures the four supported departments exist. If a legacy `IT` department exists, its complaints and users are moved to `Technical`; the old `IT` department is deactivated, not deleted. Assignments and status history are retained.
