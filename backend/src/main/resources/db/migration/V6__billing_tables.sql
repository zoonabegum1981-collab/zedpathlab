CREATE TABLE invoice (
 id UUID PRIMARY KEY,
 tenant_id UUID NOT NULL REFERENCES lab_tenant(id),
 patient_id UUID NOT NULL REFERENCES patient(id),
 order_id UUID NOT NULL REFERENCES lab_order(id),
 invoice_number VARCHAR(50) NOT NULL,
 currency CHAR(3) NOT NULL DEFAULT 'INR',
 status VARCHAR(24) NOT NULL CHECK(status IN ('OPEN','PARTIALLY_PAID','PAID')),
 subtotal NUMERIC(14,2) NOT NULL,
 tax_amount NUMERIC(14,2) NOT NULL,
 total_amount NUMERIC(14,2) NOT NULL,
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 created_by UUID REFERENCES app_user(id),
 UNIQUE(tenant_id,invoice_number)
);
CREATE TABLE invoice_line (
 id UUID PRIMARY KEY,
 invoice_id UUID NOT NULL REFERENCES invoice(id) ON DELETE CASCADE,
 description VARCHAR(240) NOT NULL,
 quantity NUMERIC(12,3) NOT NULL,
 unit_price NUMERIC(14,2) NOT NULL,
 line_total NUMERIC(14,2) NOT NULL
);
CREATE TABLE invoice_payment (
 id UUID PRIMARY KEY,
 invoice_id UUID NOT NULL REFERENCES invoice(id),
 amount NUMERIC(14,2) NOT NULL,
 method VARCHAR(30) NOT NULL,
 reference VARCHAR(120),
 status VARCHAR(20) NOT NULL DEFAULT 'RECORDED',
 received_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 received_by UUID REFERENCES app_user(id)
);
CREATE INDEX idx_invoice_tenant_created ON invoice(tenant_id,created_at DESC);
CREATE INDEX idx_payment_invoice ON invoice_payment(invoice_id,received_at DESC);
