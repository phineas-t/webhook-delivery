package com.provider.webhook_delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

class WebhookDeliveryApplicationTests extends IntegrationTestBase {

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void contextLoads() {
	}

	@Test
	void flywayCreatedTheCoreTables() {
		List<String> tables = jdbc.queryForList(
				"SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'",
				String.class);

		assertThat(tables).contains(
				"tenants", "webhook_endpoints", "endpoint_event_types",
				"events", "deliveries", "outbox","api_keys");
	}

	@Test
	void databaseRejectsDuplicateDeliveryForSameEventAndEndpoint() {
		UUID tenantId = jdbc.queryForObject(
				"INSERT INTO tenants (name) VALUES ('acme') RETURNING id", UUID.class);
		UUID endpointId = jdbc.queryForObject(
				"INSERT INTO webhook_endpoints (tenant_id, url, secret) "
						+ "VALUES (?, 'https://example.com/hook', 's3cret') RETURNING id",
				UUID.class, tenantId);
		UUID eventId = jdbc.queryForObject(
				"INSERT INTO events (tenant_id, type, payload) "
						+ "VALUES (?, 'invoice.paid', '{}'::jsonb) RETURNING id",
				UUID.class, tenantId);

		String insertDelivery =
				"INSERT INTO deliveries (tenant_id, event_id, endpoint_id) VALUES (?, ?, ?)";
		jdbc.update(insertDelivery, tenantId, eventId, endpointId);

		assertThatThrownBy(() -> jdbc.update(insertDelivery, tenantId, eventId, endpointId))
				.isInstanceOf(DuplicateKeyException.class);
	}

	@Test
	void idempotencyKeysAreUniquePerTenantAndOptional() {
		UUID tenantA = jdbc.queryForObject(
				"INSERT INTO tenants (name) VALUES ('globex') RETURNING id", UUID.class);
		UUID tenantB = jdbc.queryForObject(
				"INSERT INTO tenants (name) VALUES ('initech') RETURNING id", UUID.class);

		String withoutKey =
				"INSERT INTO events (tenant_id, type, payload) VALUES (?, 'invoice.paid', '{}'::jsonb)";
		String withKey = "INSERT INTO events (tenant_id, type, payload, idempotency_key) "
				+ "VALUES (?, 'invoice.paid', '{}'::jsonb, ?)";

		// Events without a key never collide with each other.
		jdbc.update(withoutKey, tenantA);
		jdbc.update(withoutKey, tenantA);

		// The same key twice for one tenant is rejected by the database.
		jdbc.update(withKey, tenantA, "key-1");
		assertThatThrownBy(() -> jdbc.update(withKey, tenantA, "key-1"))
				.isInstanceOf(DuplicateKeyException.class);

		// Another tenant may use the same key string.
		jdbc.update(withKey, tenantB, "key-1");
	}

}