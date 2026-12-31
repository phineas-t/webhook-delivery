package com.provider.webhook_delivery.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ApiKeyHasherTest {

    @Test
    void matchesTheKnownSha256TestVector() {
        assertThat(ApiKeyHasher.sha256Hex("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void producesA64CharacterLowercaseHexString() {
        assertThat(ApiKeyHasher.sha256Hex("whk_anything")).matches("[0-9a-f]{64}");
    }

    @Test
    void sameInputGivesSameHashAndDifferentInputGivesDifferentHash() {
        assertThat(ApiKeyHasher.sha256Hex("key-1")).isEqualTo(ApiKeyHasher.sha256Hex("key-1"));
        assertThat(ApiKeyHasher.sha256Hex("key-1")).isNotEqualTo(ApiKeyHasher.sha256Hex("key-2"));
    }
}