package com.provider.webhook_delivery.security;

import java.util.UUID;

public record TenantPrincipal(UUID tenantId, UUID apiKeyId) {
}