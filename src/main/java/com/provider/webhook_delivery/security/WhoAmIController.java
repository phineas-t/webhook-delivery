package com.provider.webhook_delivery.security;

import java.util.UUID;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.provider.webhook_delivery.tenant.Tenant;
import com.provider.webhook_delivery.tenant.TenantRepository;

@RestController
@RequestMapping("/v1")
public class WhoAmIController {

    private final TenantRepository tenants;

    public WhoAmIController(TenantRepository tenants) {
        this.tenants = tenants;
    }

    @GetMapping("/whoami")
    public WhoAmIResponse whoAmI(@AuthenticationPrincipal TenantPrincipal principal) {
        Tenant tenant = tenants.findById(principal.tenantId()).orElseThrow();
        return new WhoAmIResponse(tenant.getId(), tenant.getName(), principal.apiKeyId());
    }

    public record WhoAmIResponse(UUID tenantId, String tenantName, UUID apiKeyId) {
    }
}