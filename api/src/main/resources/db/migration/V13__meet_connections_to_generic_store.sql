-- Meet connections move onto the generic connection store (V12): the OAuth refresh token becomes the
-- encrypted `credentials` secret, google_email/target_resource become `config`, the Workspace-Events
-- subscription name becomes `external_ref` (event routing) and its expiry `external_ref_expire_at`
-- (renewal sweeps), and the connection is user-scoped (MEET). No data is migrated (a clean reset).
DROP TABLE IF EXISTS meet_connections;
