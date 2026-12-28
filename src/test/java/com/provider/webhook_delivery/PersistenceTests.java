package com.provider.webhook_delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import com.provider.webhook_delivery.endpoint.EndpointStatus;
import com.provider.webhook_delivery.endpoint.WebhookEndpoint;
import com.provider.webhook_delivery.endpoint.WebhookEndpointRepository;
import com.provider.webhook_delivery.event.Event;
import com.provider.webhook_delivery.event.EventRepository;
import com.provider.webhook_delivery.tenant.ApiKey;
import com.provider.webhook_delivery.tenant.ApiKeyRepository;
import com.provider.webhook_delivery.tenant.Tenant;
import com.provider.webhook_delivery.tenant.TenantRepository;

import jakarta.persistence.EntityManager;

@Transactional
class PersistenceTests extends IntegrationTestBase {

    @Autowired
    TenantRepository tenants;

    @Autowired
    ApiKeyRepository apiKeys;

    @Autowired
    WebhookEndpointRepository endpoints;

    @Autowired
    EventRepository events;

    @Autowired
    EntityManager em;

    @Test
    void endpointRoundTripsWithItsEventTypes() {
        Tenant tenant = tenants.save(new Tenant("acme"));
        WebhookEndpoint endpoint = endpoints.saveAndFlush(new WebhookEndpoint(
                tenant.getId(), "https://example.com/hook", "secret-1",
                Set.of("invoice.paid", "invoice.failed")));
        em.clear();

        WebhookEndpoint loaded = endpoints
                .findByIdAndTenantId(endpoint.getId(), tenant.getId()).orElseThrow();

        assertThat(loaded.getUrl()).isEqualTo("https://example.com/hook");
        assertThat(loaded.getStatus()).isEqualTo(EndpointStatus.ACTIVE);
        assertThat(loaded.getEventTypes()).containsExactlyInAnyOrder("invoice.paid", "invoice.failed");
    }

    @Test
    void endpointLookupIsScopedToTheTenant() {
        Tenant a = tenants.save(new Tenant("tenant-a"));
        Tenant b = tenants.save(new Tenant("tenant-b"));
        WebhookEndpoint endpoint = endpoints.saveAndFlush(new WebhookEndpoint(
                a.getId(), "https://a.example/hook", "secret-a", Set.of("invoice.paid")));

        assertThat(endpoints.findByIdAndTenantId(endpoint.getId(), a.getId())).isPresent();
        assertThat(endpoints.findByIdAndTenantId(endpoint.getId(), b.getId())).isEmpty();
    }

    @Test
    void revokedApiKeysAreNotFound() {
        Tenant tenant = tenants.save(new Tenant("initech"));
        ApiKey active = new ApiKey(tenant.getId(), "billing", "whk_aaaa", "hash-active");
        ApiKey revoked = new ApiKey(tenant.getId(), "old key", "whk_bbbb", "hash-revoked");
        revoked.revoke();
        apiKeys.saveAll(List.of(active, revoked));
        apiKeys.flush();

        assertThat(apiKeys.findByKeyHashAndRevokedAtIsNull("hash-active")).isPresent();
        assertThat(apiKeys.findByKeyHashAndRevokedAtIsNull("hash-revoked")).isEmpty();
    }

    @Test
    void eventPayloadIsStoredAsAJsonObject() {
        Tenant tenant = tenants.save(new Tenant("globex"));
        Event event = events.saveAndFlush(
                new Event(tenant.getId(), "invoice.paid", "{\"amount\":4900}", null));

        Object amount = em.createNativeQuery("SELECT payload->>'amount' FROM events WHERE id = :id")
                .setParameter("id", event.getId())
                .getSingleResult();

        assertThat(amount).isEqualTo("4900");
    }

    @Test
    void databaseRejectsDuplicateIdempotencyKeyForSameTenant() {
        Tenant tenant = tenants.save(new Tenant("umbrella"));
        events.saveAndFlush(new Event(tenant.getId(), "invoice.paid", "{}", "key-1"));

        assertThatThrownBy(() -> events.saveAndFlush(
                new Event(tenant.getId(), "invoice.paid", "{}", "key-1")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}