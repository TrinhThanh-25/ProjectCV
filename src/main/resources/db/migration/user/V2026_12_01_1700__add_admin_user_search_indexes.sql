-- Admin user list and search (admin user management, issue 03). Expand-only: indexes only.
-- Trigram indexes serve "contains" searches on the email and the display name, ignoring case. The email is stored in
-- lower case, so the plain column is indexed; the display name keeps its case, so its lower() is.
CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE INDEX ix_users_email_trgm ON identity.users USING gin (email gin_trgm_ops);
CREATE INDEX ix_users_display_name_trgm ON identity.users USING gin (lower(display_name) gin_trgm_ops);
-- The default sort of the list, newest first.
CREATE INDEX ix_users_created_at ON identity.users (created_at);
