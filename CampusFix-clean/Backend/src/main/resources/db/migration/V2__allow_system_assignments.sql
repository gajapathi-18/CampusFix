-- Automatic assignments are made by the system, not by an admin, so assigned_by must be optional.
ALTER TABLE assignments MODIFY assigned_by BIGINT NULL;
