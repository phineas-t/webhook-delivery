-- API keys: how a producer proves who it is.
-- We never store the key itself, only its SHA-256 hash.
CREATE TABLE api_keys (
                          id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
                          tenant_id   UUID        NOT NULL REFERENCES tenants (id),
                          name        TEXT        NOT NULL,
                          key_prefix  VARCHAR(16) NOT NULL,
                          key_hash    VARCHAR(64) NOT NULL UNIQUE,
                          created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
                          revoked_at  TIMESTAMPTZ
);

CREATE INDEX idx_api_keys_tenant ON api_keys (tenant_id);

-- Idempotency: a producer-supplied key that makes retried requests safe.
-- It is optional, so the column allows NULL.
ALTER TABLE events ADD COLUMN idempotency_key TEXT;

ALTER TABLE events
    ADD CONSTRAINT uq_events_tenant_idempotency UNIQUE (tenant_id, idempotency_key);