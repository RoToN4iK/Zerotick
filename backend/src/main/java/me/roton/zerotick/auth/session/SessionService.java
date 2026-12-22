package me.roton.zerotick.auth.session;

import me.roton.zerotick.auth.config.AuthProperties;
import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.user.User;
import me.roton.zerotick.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class SessionService {
    private final RefreshTokenRepository tokens;
    private final UserRepository users;
    private final AuthProperties props;
    private final SecureRandom random = new SecureRandom();

    public SessionService(RefreshTokenRepository tokens, UserRepository users, AuthProperties props) {
        this.tokens = tokens;
        this.users = users;
        this.props = props;
    }

    @Transactional
    public String open(User user) {
        Instant now = Instant.now();

        tokens.deleteByUserIdAndExpiresAtBefore(user.getId(), now);

        byte[] bytes = new byte[32];
        random.nextBytes(bytes);

        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        tokens.save(new RefreshToken(user.getId(), hash(token), now.plus(props.refreshTtl())));
        return token;
    }

    @Transactional(readOnly = true)
    public User resume(String token) {
        User user = tokens.findByTokenHash(hash(token))
            .filter(t -> t.getExpiresAt().isAfter(Instant.now()))
            .flatMap(t -> users.findById(t.getUserId()))
            .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, ErrorCode.INVALID_REFRESH_TOKEN, "Invalid refresh token"));

        if (user.isBlocked()) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCode.ACCOUNT_BLOCKED, "Account is blocked");
        }

        return user;
    }

    @Transactional
    public void close(String token) {
        tokens.deleteByTokenHash(hash(token));
    }

    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

}
