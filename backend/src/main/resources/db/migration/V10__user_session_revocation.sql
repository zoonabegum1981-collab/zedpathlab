ALTER TABLE app_user
  ADD COLUMN token_version INTEGER NOT NULL DEFAULT 0;

COMMENT ON COLUMN app_user.token_version IS
  'Incrementing this value invalidates every previously issued JWT for the user.';
