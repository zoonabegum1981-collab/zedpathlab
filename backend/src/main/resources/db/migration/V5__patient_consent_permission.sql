INSERT INTO app_permission(code,description) VALUES
('PATIENT_CONSENT_MANAGE','Record or withdraw patient SMS notification consent')
ON CONFLICT(code) DO NOTHING;
