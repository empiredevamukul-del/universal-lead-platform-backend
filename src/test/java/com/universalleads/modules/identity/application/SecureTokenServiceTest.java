package com.universalleads.modules.identity.application;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SecureTokenServiceTest {

    private final SecureTokenService service = new SecureTokenService();

    @Test
    void generatesDistinct64CharacterHexTokens() {
        String first = service.generateToken();
        String second = service.generateToken();

        assertThat(first).matches("^[a-f0-9]{64}$");
        assertThat(second).matches("^[a-f0-9]{64}$");
        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void hashesAreStableAndDoNotContainTheRawToken() {
        String token = service.generateToken();

        String hash = service.hash(token);

        assertThat(hash).matches("^[a-f0-9]{64}$").isEqualTo(service.hash(token)).isNotEqualTo(token);
    }
}
