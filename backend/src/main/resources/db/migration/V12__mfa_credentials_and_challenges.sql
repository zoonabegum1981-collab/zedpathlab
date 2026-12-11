-- MFA credential, challenge and one-time recovery-code storage.
ALTER TABLE app_user ADD CONSTRAINT uq_app_user_tenant_identity UNIQUE (tenant_id, id);
-- TOTP secrets are encrypted by the application before insertion; recovery codes are one-way hashed.
CREATE TABLE user_mfa_credential (
  user_id UUID PRIMARY KEY REFERENCES app_user(id) ON DELETE CASCADE,
  tenant_id UUID NOT NULL REFERENCES lab_tenant(id),
  pending_secret_ciphertext TEXT,
  secret_ciphertext TEXT,
  enabled_at TIMESTAMPTZ,
  failed_attempts INTEGER NOT NULL DEFAULT 0 CHECK (failed_attempts >= 0),
  last_totp_step BIGINT,
  locked_until TIMESTAMPTZ,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT uq_user_mfa_credential_tenant UNIQUE (tenant_id, user_id),
  CONSTRAINT fk_user_mfa_credential_tenant_user FOREIGN KEY (tenant_id,user_id) REFERENCES app_user(tenant_id,id) ON DELETE CASCADE,
  CONSTRAINT ck_mfa_enabled_has_secret CHECK (enabled_at IS NULL OR secret_ciphertext IS NOT NULL)
);
CREATE TABLE mfa_auth_challenge (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  token_hash CHAR(64) NOT NULL UNIQUE,
  user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
  tenant_id UUID NOT NULL REFERENCES lab_tenant(id),
  purpose VARCHAR(16) NOT NULL CHECK (purpose IN ('LOGIN','SETUP')),
  expires_at TIMESTAMPTZ NOT NULL,
  attempts INTEGER NOT NULL DEFAULT 0 CHECK (attempts >= 0),
  consumed_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT uq_mfa_challenge_tenant UNIQUE (tenant_id, user_id, id),
  CONSTRAINT fk_mfa_challenge_tenant_user FOREIGN KEY (tenant_id,user_id) REFERENCES app_user(tenant_id,id) ON DELETE CASCADE
);
CREATE INDEX idx_mfa_challenge_expiry ON mfa_auth_challenge(expires_at) WHERE consumed_at IS NULL;
CREATE TABLE user_mfa_recovery_code (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
  tenant_id UUID NOT NULL REFERENCES lab_tenant(id),
  code_hash VARCHAR(100) NOT NULL,
  used_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT fk_user_mfa_recovery_tenant_user FOREIGN KEY (tenant_id,user_id) REFERENCES app_user(tenant_id,id) ON DELETE CASCADE
);
CREATE INDEX idx_mfa_recovery_unused ON user_mfa_recovery_code(tenant_id, user_id) WHERE used_at IS NULL;
