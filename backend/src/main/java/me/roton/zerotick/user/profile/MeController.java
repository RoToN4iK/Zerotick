package me.roton.zerotick.user.profile;

import me.roton.zerotick.bidding.BidderAlias;
import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

@RestController
public class MeController {
    private final UserRepository users;
    private final BidderAlias alias;

    public MeController(UserRepository users, BidderAlias alias) {
        this.users = users;
        this.alias = alias;
    }

    @GetMapping("/api/me")
    MeResponse me(@AuthenticationPrincipal Jwt jwt) {
        return users.findById(Long.valueOf(Objects.requireNonNull(jwt.getSubject())))
            .map(user -> MeResponse.from(user, alias.of(user.getId())))
            .orElseThrow(() -> new ApiException(
                HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHENTICATED, "User no longer exists"
            ));
    }
}
