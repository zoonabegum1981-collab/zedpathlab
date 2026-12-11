-- Audit records are append-only at the application database layer.
-- Administrative database superusers can still alter schema/disable triggers; production
-- deployments must additionally restrict database roles and protect backups/log exports.
CREATE OR REPLACE FUNCTION reject_audit_event_mutation()
RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
  RAISE EXCEPTION 'audit_event rows are append-only';
END;
$$;

CREATE TRIGGER audit_event_no_update
BEFORE UPDATE ON audit_event
FOR EACH ROW EXECUTE FUNCTION reject_audit_event_mutation();

CREATE TRIGGER audit_event_no_delete
BEFORE DELETE ON audit_event
FOR EACH ROW EXECUTE FUNCTION reject_audit_event_mutation();
