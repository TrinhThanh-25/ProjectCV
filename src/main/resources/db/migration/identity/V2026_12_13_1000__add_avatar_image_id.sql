-- The Avatar of a User's Profile (profile-and-avatar, ticket 02). Expand-only: a nullable column and its index.
-- No foreign key to images: the Avatar is checked through media before it is stored, and a confirmed Image is never
-- deleted, so the key would guard nothing.
ALTER TABLE users ADD COLUMN avatar_image_id uuid NULL;

CREATE INDEX ix_users_avatar_image_id ON users (avatar_image_id);
