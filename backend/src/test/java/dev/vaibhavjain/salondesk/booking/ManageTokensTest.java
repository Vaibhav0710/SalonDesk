package dev.vaibhavjain.salondesk.booking;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ManageTokensTest {

    private final ManageTokens tokens = new ManageTokens();

    @Test
    void tokensAre43CharsUrlSafeAndUnique() {
        String first = tokens.newToken();
        String second = tokens.newToken();

        assertThat(first).hasSize(43).matches("^[A-Za-z0-9_-]{43}$");
        assertThat(second).hasSize(43).matches("^[A-Za-z0-9_-]{43}$");
        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void hashIs64LowercaseHexCharsAndDeterministic() {
        String token = tokens.newToken();
        String hash1 = ManageTokens.hash(token);
        String hash2 = ManageTokens.hash(token);

        assertThat(hash1).hasSize(64).matches("^[0-9a-f]{64}$");
        assertThat(hash1).isEqualTo(hash2);
        assertThat(hash1).isNotEqualTo(token);
    }
}
