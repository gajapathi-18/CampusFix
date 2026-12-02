# CampusFix

CampusFix is a campus maintenance and complaint management system. Students report campus issues and track their progress, administrators review, prioritise and assign them, and maintenance staff update the work they are assigned.

## Features

- User registration and login with BCrypt password hashing, configurable registration controls, and Admin-managed account provisioning.
- Clear Admin & Staff sign-in entry at `/admin/login`; public registration remains student-only.
- Complaint submission, automatic department routing, and status history.
- Structured building, floor, and room details with optional free-text location notes.
- Similar open report suggestions for the same category and location; students and staff can support an existing report once instead of creating duplicates.
- Priority-based target resolution dates (Urgent: 4 hours, High: 24 hours, Medium: 3 days, Low: 7 days), with overdue indicators across student, Admin, and maintenance views.
- Expandable complaint progress timelines and a seven-day reopen window for the original submitter after resolution or closure.
- Optional complaint photo evidence (up to 3 JPEG/PNG images, 5 MB each), stored in MySQL and visible to the submitter, Admins, and assigned maintenance staff.
- Complaint discussion threads let the submitter, Admins, and currently assigned maintenance staff exchange follow-up messages, with in-app notifications to the other participants.
- Automatic staff assignment: each routed complaint goes to the least-loaded maintenance staff member in its department, with a capacity limit, fair rotation on ties, priority override for urgent work, and a retry sweep for anything left waiting. Admins can still assign manually, re-run auto-assignment per complaint, or assign all pending complaints in one click.
- Admin staff workload panel showing open tasks per maintenance staff member.
- Admin complaint search and filters, CSV exports, priority updates, staff assignment, dashboard statistics, feedback, and escalation alerts.
- Maintenance staff task dashboard with status updates.
- In-app notifications with an unread count and actions to mark one or all as read.
- React dashboards for students, administrators, and maintenance staff.
- Automatic escalation of overdue high-priority complaints.

## Tech stack

- **Backend:** Java 25, Spring Boot, Spring MVC, Spring Data JPA, Spring Security, Bean Validation, Maven
- **Database:** MySQL
- **Frontend:** React, Vite, React Router, Axios, lucide-react

## Project structure

```
CampusFix/
├── Backend/              Spring Boot API (Java 25, Maven)
│   └── src/main/resources/db/migration/   Flyway migrations (database schema source of truth)
├── frontend/             React + Vite single-page app
│   └── src/
│       ├── api/          Axios client
│       ├── components/   Reusable UI pieces
│       ├── context/      Authentication state
│       ├── pages/        Route-level screens
│       └── styles/       Stylesheets
├── docs/                 Configuration, deployment and API documentation
├── docker-compose.yml    MySQL + API + Nginx frontend stack
└── .env.example          Template for environment variables
```

## Quick start with Docker

Requires Docker with Compose.

```bash
cp .env.example .env        # then set unique MYSQL_PASSWORD and MYSQL_ROOT_PASSWORD
docker compose up --build -d
```

Open <http://localhost:8088>. To create the first Admin account, follow [Initial Admin account](docs/CONFIGURATION.md#initial-admin-account). This stack is for local and staging use only; see [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) before exposing it.

## Run locally for development

- Java 25
- Node.js and npm
- MySQL

Create the database (`CREATE DATABASE campusfix_db;`) and set the connection variables described in [docs/CONFIGURATION.md](docs/CONFIGURATION.md). Then open two terminals from the project root.

**Backend** (API on <http://localhost:8080/api>):

```bash
cd Backend
./mvnw spring-boot:run        # Windows: .\mvnw.cmd spring-boot:run
```

**Frontend** (app on <http://localhost:5173>, `/api` is proxied to the backend):

```bash
cd frontend
npm install
npm run dev
```

## Tests and checks

```bash
cd Backend  && ./mvnw test               # needs a reachable MySQL database
cd frontend && npm run lint && npm run build
```

The same checks run in GitHub Actions on every push and pull request.

## Documentation

- [Configuration](docs/CONFIGURATION.md): environment variables, first Admin, account onboarding
- [Deployment](docs/DEPLOYMENT.md): Docker staging and the checklist before official campus use
- [API reference](docs/API.md): endpoints, automatic assignment rules, notification format, Postman setup
