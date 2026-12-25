-- Tenants: the customers of this platform. Everything else belongs to exactly one tenant.
CREATE TABLE tenants (
                         id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
                         name        TEXT        NOT NULL,
                         created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Endpoints: the URLs that want to receive events, and the secret used to sign what we send them.
CREATE TABLE webhook_endpoints (
                                   id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
                                   tenant_id   UUID        NOT NULL REFERENCES tenants (id),
                                   url         TEXT        NOT NULL,
                                   secret      TEXT        NOT NULL,
                                   status      VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
                                       CHECK (status IN ('ACTIVE', 'DISABLED')),
                                   created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_endpoints_tenant ON webhook_endpoints (tenant_id);

-- Which event types each endpoint subscribes to (for example 'invoice.paid').
CREATE TABLE endpoint_event_types (
                                      endpoint_id UUID NOT NULL REFERENCES webhook_endpoints (id) ON DELETE CASCADE,
                                      event_type  TEXT NOT NULL,
                                      PRIMARY KEY (endpoint_id, event_type)
);

CREATE INDEX idx_endpoint_event_types_type ON endpoint_event_types (event_type);

-- Events: things that happened in a producer's system. Never deleted by the delivery process.
CREATE TABLE events (
                        id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
                        tenant_id   UUID        NOT NULL REFERENCES tenants (id),
                        type        TEXT        NOT NULL,
                        payload     JSONB       NOT NULL,
                        created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_events_tenant_created ON events (tenant_id, created_at DESC);

-- Deliveries: one row per (event, endpoint) pair. This is where retry state lives.
CREATE TABLE deliveries (
                            id               UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
                            tenant_id        UUID        NOT NULL REFERENCES tenants (id),
                            event_id         UUID        NOT NULL REFERENCES events (id),
                            endpoint_id      UUID        NOT NULL REFERENCES webhook_endpoints (id),
                            status           VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                                CHECK (status IN ('PENDING', 'RETRYING', 'DELIVERED', 'DEAD')),
                            attempt_count    INT         NOT NULL DEFAULT 0,
                            next_attempt_at  TIMESTAMPTZ,
                            last_error       TEXT,
                            created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
                            updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
                            CONSTRAINT uq_delivery_event_endpoint UNIQUE (event_id, endpoint_id)
);

CREATE INDEX idx_deliveries_due ON deliveries (next_attempt_at) WHERE status = 'RETRYING';
CREATE INDEX idx_deliveries_tenant_status ON deliveries (tenant_id, status);
CREATE INDEX idx_deliveries_endpoint ON deliveries (endpoint_id);

-- Outbox: a to-do list of "publish a job for this delivery to the queue".
CREATE TABLE outbox (
                        id           BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                        delivery_id  UUID        NOT NULL REFERENCES deliveries (id),
                        created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
                        published_at TIMESTAMPTZ
);

CREATE INDEX idx_outbox_unpublished ON outbox (id) WHERE published_at IS NULL;