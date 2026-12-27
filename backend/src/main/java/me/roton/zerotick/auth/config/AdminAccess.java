package me.roton.zerotick.auth.config;

import me.roton.zerotick.user.Role;
import me.roton.zerotick.user.UserRepository;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

@Component
public class AdminAccess implements AuthorizationManager<RequestAuthorizationContext> {
    private final UserRepository users;

    public AdminAccess(UserRepository users) {
        this.users = users;
    }

    @Override
    public AuthorizationResult authorize(
        Supplier<? extends Authentication> authentication, RequestAuthorizationContext context
    ) {
        return new AuthorizationDecision(isAdmin(authentication.get()));
    }

    private boolean isAdmin(Authentication authentication) {
        if (!(authentication instanceof JwtAuthenticationToken jwt)) {
            return false;
        }

        Long id = Long.valueOf(jwt.getName());
        return users.existsByIdAndRoleAndBlockedFalse(id, Role.ADMIN);
    }
}
