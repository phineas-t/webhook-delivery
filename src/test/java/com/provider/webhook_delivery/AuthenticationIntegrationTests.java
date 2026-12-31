package com.provider.webhook_delivery;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;

import com.provider.webhook_delivery.security.ApiKeyHasher;
import com.provider.webhook_delivery.tenant.ApiKey;
import com.provider.webhook_delivery.tenant.ApiKeyRepository;
import com.provider.webhook_delivery.tenant.Tenant;
import com.provider.webhook_delivery.tenant.TenantRepository;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthenticationIntegrationTests extends IntegrationTestBase {

    @Value("${local.server.port}")
    int port;

    @Autowired
    TenantRepository tenants;

    @Autowired
    ApiKeyRepository apiKeys;

    RestClient http;

    @BeforeEach
    void createHttpClient() {
        http = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .defaultStatusHandler(status -> true, (request, response) -> { })
                .build();
    }

    @Test
    void healthEndpointIsPublic() {
        assertThat(get("/actuator/health", null).getStatusCode().value()).isEqualTo(200);
    }

    @Test
    void requestWithoutAKeyIsRejected() {
        assertThat(get("/v1/whoami", null).getStatusCode().value()).isEqualTo(401);
    }

    @Test
    void unknownKeyIsRejected() {
        assertThat(get("/v1/whoami", "whk_this_key_does_not_exist").getStatusCode().value()).isEqualTo(401);
    }

    @Test
    void validKeyIsAcceptedAndResolvesToItsTenant() {
        Tenant tenant = tenants.save(new Tenant("acme-auth"));
        String key = issueKey(tenant, false);

        ResponseEntity<String> response = get("/v1/whoami", key);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).contains("\"tenantName\":\"acme-auth\"");
    }

    @Test
    void revokedKeyIsRejected() {
        Tenant tenant = tenants.save(new Tenant("globex-auth"));
        String key = issueKey(tenant, true);

        assertThat(get("/v1/whoami", key).getStatusCode().value()).isEqualTo(401);
    }

    @Test
    void eachKeyResolvesToItsOwnTenantOnly() {
        Tenant first = tenants.save(new Tenant("first-tenant"));
        Tenant second = tenants.save(new Tenant("second-tenant"));
        String firstKey = issueKey(first, false);
        String secondKey = issueKey(second, false);

        assertThat(get("/v1/whoami", firstKey).getBody()).contains("first-tenant");
        assertThat(get("/v1/whoami", secondKey).getBody()).contains("second-tenant");
        assertThat(get("/v1/whoami", firstKey).getBody()).doesNotContain("second-tenant");
    }

    private String issueKey(Tenant tenant, boolean revoked) {
        String rawKey = "whk_test_" + UUID.randomUUID();
        ApiKey key = new ApiKey(tenant.getId(), "test key", rawKey.substring(0, 8),
                ApiKeyHasher.sha256Hex(rawKey));
        if (revoked) {
            key.revoke();
        }
        apiKeys.save(key);
        return rawKey;
    }

    private ResponseEntity<String> get(String path, String key) {
        return http.get()
                .uri(path)
                .headers(headers -> {
                    if (key != null) {
                        headers.setBearerAuth(key);
                    }
                })
                .retrieve()
                .toEntity(String.class);
    }
}