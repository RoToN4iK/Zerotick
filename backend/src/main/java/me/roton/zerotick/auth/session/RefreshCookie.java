package me.roton.zerotick.auth.session;

import me.roton.zerotick.auth.config.AuthProperties;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class RefreshCookie {
    public static final String NAME = "refresh_token";

    private final AuthProperties props;

    public RefreshCookie(AuthProperties props) {
        this.props = props;
    }

    public String create(String token) {
        return build(token, props.refreshTtl());
    }

    public String clear() {
        return build("", Duration.ZERO);
    }

    private String build(String value, Duration maxAge) {
        return ResponseCookie.from(NAME, value)
            .httpOnly(true)
            .secure(props.cookieSecure())
            .sameSite("Strict")
            .path("/api/auth")
            .maxAge(maxAge)
            .build()
            .toString();
    }
}
