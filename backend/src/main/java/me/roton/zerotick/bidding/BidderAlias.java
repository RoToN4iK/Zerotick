package me.roton.zerotick.bidding;

import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;

@Component
public class BidderAlias {
    private final SecretKey key;

    public BidderAlias(SecretKey key) {
        this.key = key;
    }

    public String ofNullable(Long userId) {
        return userId == null ? null : of(userId);
    }

    public String of(long userId) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            byte[] hash = mac.doFinal(("bidder:" + userId).getBytes(StandardCharsets.UTF_8));

            return "Bidder #" + HexFormat.of().withUpperCase().formatHex(hash, 0, 3);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
