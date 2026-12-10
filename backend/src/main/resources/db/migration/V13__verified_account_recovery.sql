-- Email ownership and single-use account recovery tokens.
ALTER TABLE app_user ADD COLUMN email_verified BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE account_recovery_token (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  token_hash CHAR(64) NOT NULL UNIQUE,
  tenant_id UUID NOT NULL,
  user_id UUID NOT NULL,
  purpose VARCHAR(24) NOT NULL CHECK (purpose IN ('VERIFY_EMAIL','PASSWORD_RESET')),
  expires_at TIMESTAMPTZ NOT NULL,
  consumed_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT fk_account_recovery_tenant_user
    FOREIGN KEY (tenant_id,user_id) REFERENCES app_user(tenant_id,id) ON DELETE CASCADE
);
CREATE INDEX idx_account_recovery_user_purpose_created
  ON account_recovery_token(tenant_id,user_id,purpose,created_at DESC);
CREATE INDEX idx_account_recovery_expiry
  ON account_recovery_token(expires_at) WHERE consumed_at IS NULL;
