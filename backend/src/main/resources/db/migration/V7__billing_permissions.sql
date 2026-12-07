INSERT INTO app_permission(code,description) VALUES ('BILLING_READ','View invoices and payments'),('BILLING_MANAGE','Create invoices and record payments') ON CONFLICT(code) DO NOTHING;
