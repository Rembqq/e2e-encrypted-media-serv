-- Existing users retain the legacy username-based derivation until they opt in
-- to a dedicated key-migration flow. New users receive a random salt.
ALTER TABLE users ADD COLUMN IF NOT EXISTS encryption_salt VARCHAR(128);
