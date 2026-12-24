package me.roton.zerotick.bidding;

import org.junit.jupiter.api.Test;

import javax.crypto.spec.SecretKeySpec;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class BidderAliasTest {
    private final BidderAlias alias = alias("first-secret-first-secret-first-secret");

    @Test
    void aliasIsStableAndHidesUser() {
        assertThat(alias.of(42)).matches("Bidder #[0-9A-F]{4}").isEqualTo(alias.of(42));
    }

    @Test
    void usersGetDifferentAliases() {
        Set<String> aliases = new HashSet<>();
        for (long id = 1; id <= 20; id++) {
            aliases.add(alias.of(id));
        }
        assertThat(aliases).hasSizeGreaterThan(18);
    }

    @Test
    void aliasDependsOnSecret() {
        BidderAlias other = alias("other-secret-other-secret-other-secret");

        assertThat(alias.of(1) + alias.of(2)).isNotEqualTo(other.of(1) + other.of(2));
    }

    private static BidderAlias alias(String secret) {
        return new BidderAlias(new SecretKeySpec(secret.getBytes(), "HmacSHA256"));
    }
}
