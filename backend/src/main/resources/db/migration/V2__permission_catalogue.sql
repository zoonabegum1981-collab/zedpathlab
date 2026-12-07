INSERT INTO app_permission(code,description) VALUES
('PATIENT_READ','View patient records'),
('PATIENT_CREATE','Register patients'),
('TEST_READ','View laboratory test catalogue'),
('TEST_MANAGE','Create and update catalogue tests'),
('ORDER_READ','View laboratory orders'),
('ORDER_CREATE','Create laboratory orders'),
('SPECIMEN_READ','View specimen records'),
('SPECIMEN_UPDATE','Update specimen lifecycle'),
('RESULT_READ','View test results'),
('RESULT_ENTER','Enter test results'),
('REPORT_AUTHORIZE','Authorize laboratory reports'),
('USER_ADMIN','Administer user accounts and role assignments'),
('LICENSE_ADMIN','Manage product licenses'),
('LAB_CONFIGURE','Configure laboratory settings')
ON CONFLICT(code) DO NOTHING;
