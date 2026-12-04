-- The notification module's schema (ADR-0005) and its Recipient directory (email-verification-and-reset, ticket 05):
-- who each User is to write to, projected from UserRegisteredEvent. A User ID from another module is a plain uuid
-- with no foreign key (persistence.md). Modulith runs a module's migrations on the default schema, so every object
-- is qualified.
CREATE SCHEMA IF NOT EXISTS notification;

CREATE TABLE notification.recipients
(
    user_id      uuid         NOT NULL,
    email        varchar(254) NOT NULL,
    display_name varchar(100) NOT NULL,
    created_at   timestamptz  NOT NULL,
    updated_at   timestamptz  NOT NULL,
    CONSTRAINT pk_recipients_user_id PRIMARY KEY (user_id)
);
