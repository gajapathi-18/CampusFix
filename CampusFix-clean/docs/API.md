# API reference

## API overview

| Method | Endpoint | Purpose |
|---|---|---|
| `GET` | `/api/users/csrf` | Obtain the CSRF cookie before unsafe requests |
| `POST` | `/api/users/register` | Register a Student when public registration is enabled |
| `POST` | `/api/admin/users` | Admin: provision a student or staff account |
| `POST` | `/api/users/login` | Log in and create a session |
| `POST` | `/api/users/logout` | End the current session |
| `GET` | `/api/users/me` | Get the authenticated user |
| `GET` | `/api/departments` | List departments |
| `GET` | `/api/departments/{id}` | Get a department |
| `POST` | `/api/departments` | Admin: create a department |
| `GET` | `/api/departments/{id}/maintenance-staff` | Admin: list eligible staff |
| `POST` | `/api/users/maintenance` | Admin: create a maintenance account |
| `POST` | `/api/complaints` | Submit a complaint (identity comes from the session) |
| `GET` | `/api/complaints/similar?category={category}&location={location}` | Find up to five matching active reports |
| `POST` | `/api/complaints/{complaintId}/support` | Support a matching active report once |
| `GET` | `/api/complaints` | Admin: list complaints |
| `GET` | `/api/complaints/{id}` | Get a complaint |
| `GET` | `/api/complaints/{id}/attachments` | List photo metadata for a complaint |
| `GET` | `/api/complaints/{id}/attachments/{attachmentId}` | View a complaint photo |
| `GET` | `/api/complaints/{complaintId}/comments` | View the complaint discussion |
| `POST` | `/api/complaints/{complaintId}/comments` | Add a message to the complaint discussion |
| `GET` | `/api/complaints/user/{userId}` | List a user's complaints |
| `PATCH` | `/api/complaints/{complaintId}/status` | Update status and record history |
| `GET` | `/api/complaints/{complaintId}/history` | View status history |
| `POST` | `/api/complaints/{complaintId}/reopen` | Submitter: reopen a resolved or closed complaint within seven days |
| `POST` | `/api/complaints/{complaintId}/assign` | Assign or reassign a complaint |
| `GET` | `/api/complaints/{complaintId}/assignments` | View assignment history |
| `GET` | `/api/complaints/staff/{userId}/assignments` | View a staff member's assignments |
| `GET` | `/api/admin/complaints` | Admin: filter by status, priority, category, or department |
| `GET` | `/api/admin/complaints/unassigned` | List unassigned complaints |
| `GET` | `/api/admin/complaints/{complaintId}` | Get admin complaint details |
| `PATCH` | `/api/admin/complaints/{complaintId}/priority` | Change complaint priority |
| `PATCH` | `/api/admin/complaints/{complaintId}/department?departmentId={id}` | Route a complaint to a department without assigning staff |
| `GET` | `/api/dashboard/admin` | Get admin dashboard statistics |
| `GET` | `/api/maintenance/{staffId}/dashboard` | Get maintenance dashboard and task counts |
| `GET` | `/api/maintenance/{staffId}/tasks` | List current tasks for maintenance staff |
| `GET` | `/api/notifications` | List the authenticated user's 20 most recent notifications |
| `GET` | `/api/notifications/unread-count` | Get the authenticated user's unread notification count |
| `PATCH` | `/api/notifications/{id}/read` | Mark one of the authenticated user's notifications as read |
| `PATCH` | `/api/notifications/read-all` | Mark all of the authenticated user's notifications as read |
| `POST` | `/api/feedback/{complaintId}` | Submit feedback for a resolved complaint |
| `GET` | `/api/feedback` | List feedback |
| `GET` | `/api/feedback/user/{userId}` | List feedback from a user |
| `GET` | `/api/escalations` | List escalation alerts |
| `GET` | `/actuator/health` | Health check |

All notification endpoints require an authenticated session. A user can only list or update notifications addressed to that user; notification IDs do not grant access to another user's notifications. The frontend notification bell refreshes its list and unread count every 15 seconds and supports marking an individual notification or all notifications as read.

Complaint submission accepts the existing `application/json` request format. To include photos, send `multipart/form-data` with a JSON `complaint` part and up to three `attachments` parts. Photos must be valid JPEG or PNG images, at most 5 MB each, and are stored in MySQL. Only the complaint submitter, an Admin, or the currently assigned maintenance worker can view photo metadata or image data.

The complaint request keeps `location` as a required display/search value and accepts optional `building`, `floor`, and `room` fields. The student form composes these structured values and optional location notes into `location`; older clients can continue sending just `location`. Existing complaints retain their original location text.

`GET /api/complaints/similar` matches category and location without merging reports, returning at most five most-recent `SUBMITTED`, `ASSIGNED`, or `IN_PROGRESS` reports. The response omits submitter identity and description. Only students and staff can request suggestions or support a report; users cannot support their own report, and database uniqueness ensures one support per account and report. The Admin and student complaint lists show community support counts.

Each complaint receives a target resolution date based on its priority: `URGENT` 4 hours, `HIGH` 24 hours, `MEDIUM` 3 days, and `LOW` 7 days from submission. Changing priority starts a new target window from the time of the change. Reopening starts a new target window as well. Active complaints past their target are marked overdue; resolved, rejected, and closed complaints are not shown as currently overdue.

The progress timeline is available only to the complaint submitter, an Admin, or the currently assigned maintenance worker. The original submitter can reopen a `RESOLVED` or `CLOSED` complaint up to seven days after its latest resolution or closure. Complaint responses include `reopenAvailable`, calculated by the server, so clients can decide whether to show the reopen form. `POST /api/complaints/{complaintId}/reopen` accepts an optional reason:

```json
{
  "remarks": "The leak is still active."
}
```

Reopening records a status-history entry and notifies Admins and the active assignee. If no active assignee remains, the complaint returns to `SUBMITTED` for reassignment. The API enforces the ownership and time-window checks independently of the frontend.

Complaint discussions let the submitter, an Admin, and the currently assigned maintenance worker exchange messages. Messages are stored with the author's name, role, and timestamp; new replies notify the other participants through in-app notifications. Submitters and staff can send follow-ups after resolution as well. Messages must contain 1-2000 characters. For example, `POST /api/complaints/12/comments` accepts:

```json
{
  "content": "The projector is available for inspection after 2 PM."
}
```

Discussion reads and writes enforce the same complaint access rules as complaint details. Unrelated users and previously assigned maintenance workers cannot view or post messages. Requests use the authenticated session and include the CSRF header for `POST`.

Notification list items use this response shape:

```json
{
  "id": 52,
  "recipientId": 4,
  "recipientName": "Campus user",
  "title": "Complaint update",
  "message": "A complaint was assigned to your department.",
  "type": "ASSIGNMENT",
  "relatedComplaintId": 9,
  "read": false,
  "createdAt": "2026-11-21T10:30:00"
}
```

`recipientName` and `relatedComplaintId` may be `null`. `GET /api/notifications/unread-count` returns `{"unreadCount": 2}`. Marking one notification as read returns `204 No Content`; marking all returns `{"markedRead": 2}`. Because these are authenticated API requests, keep the session cookie and send the CSRF header for both `PATCH` endpoints.

Status values are `SUBMITTED`, `ASSIGNED`, `IN_PROGRESS`, `RESOLVED`, `REJECTED`, and `CLOSED`. Priorities are `LOW`, `MEDIUM`, `HIGH`, and `URGENT`.

Automatic escalation runs every 60 seconds. Its staging threshold is configurable with `CAMPUSFIX_ESCALATION_HOURS` (default: `24`). Production requires this value to be set after the campus approves its SLA.

## Postman authentication

Keep Postman's cookie jar enabled. Call `GET /api/users/csrf` first, then include the `XSRF-TOKEN` cookie value in the `X-XSRF-TOKEN` header for `POST`, `PATCH`, and logout requests. After login, retain the `JSESSIONID` cookie for authenticated calls. The backend enforces roles and record ownership; changing frontend state does not grant API access.

The production profile always marks session cookies secure. For staging behind HTTPS, set `CAMPUSFIX_COOKIE_SECURE=true`. If the frontend is cross-site from the API, use `CAMPUSFIX_COOKIE_SAME_SITE=none` together with HTTPS. Configure the database, frontend origin, and schema validation settings for the deployment environment.

## Automatic assignment

When a complaint is routed to a department, CampusFix assigns it to the active maintenance staff member of that department with the fewest open tasks. Ties go to whoever was assigned work longest ago. Staff at `CAMPUSFIX_AUTO_ASSIGN_MAX_ACTIVE_TASKS` are skipped, except for `HIGH` and `URGENT` complaints, which always go to the least-loaded person. Complaints that cannot be assigned (no staff, or everyone at capacity) stay in the Admin queue, and a sweep retries them every 5 minutes, highest priority first. Automatic assignments are recorded as "System (Auto-assigned)" in the assignment and status history.

Admin-only endpoints:

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/api/admin/auto-assign/settings` | Whether auto-assignment is on and the per-staff capacity |
| `GET` | `/api/admin/staff-workload` | Open task count per active maintenance staff member |
| `POST` | `/api/admin/complaints/auto-assign` | Assign every routed, unassigned complaint now; returns `{ assigned, remaining }` |
| `POST` | `/api/admin/complaints/{id}/auto-assign` | Assign or reassign one complaint to the least-loaded eligible staff member |

