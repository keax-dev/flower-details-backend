\set ON_ERROR_STOP on
BEGIN;
LOCK TABLE users IN SHARE ROW EXCLUSIVE MODE;
UPDATE users
SET role = 'ADMIN', updated_at = CURRENT_TIMESTAMP
WHERE email = :'admin_email'
  AND role = 'CUSTOMER' AND active = TRUE AND deleted_at IS NULL
  AND NOT EXISTS (SELECT 1 FROM users WHERE role = 'ADMIN' AND active = TRUE AND deleted_at IS NULL)
RETURNING id, email, role;
COMMIT;
