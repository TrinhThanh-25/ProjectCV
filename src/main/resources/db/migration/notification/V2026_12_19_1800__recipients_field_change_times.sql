-- When each field of a Recipient last changed, as the event said. A change event applies only if it is newer than the
-- one already applied, so a late older event cannot overwrite a newer value (events are delivered at least once and
-- unordered). Null: no change event applied yet.
ALTER TABLE recipients
    ADD COLUMN email_changed_at        timestamptz,
    ADD COLUMN display_name_changed_at timestamptz;
