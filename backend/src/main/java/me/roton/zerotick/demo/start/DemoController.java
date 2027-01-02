package me.roton.zerotick.demo.start;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import me.roton.zerotick.auth.session.RefreshCookie;
import me.roton.zerotick.auth.session.SessionService;
import me.roton.zerotick.auth.token.TokenResponse;
import me.roton.zerotick.auth.token.TokenService;
import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.demo.bot.BotAccounts;
import me.roton.zerotick.demo.start.DemoOptions.BotOption;
import me.roton.zerotick.lane.Lane;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@SecurityRequirements
@RestController
@ConditionalOnBooleanProperty("zerotick.demo.enabled")
@EnableConfigurationProperties(PresetProperties.class)
public class DemoController {
    private final DemoService demoService;
    private final PresetProperties props;
    private final BotAccounts botAccounts;
    private final DemoRepository demos;
    private final TokenService tokenService;
    private final SessionService sessionService;
    private final RefreshCookie refreshCookie;

    public DemoController(
        DemoService demoService, PresetProperties props, BotAccounts botAccounts, DemoRepository demos,
        TokenService tokenService, SessionService sessionService, RefreshCookie refreshCookie
    ) {
        this.demoService = demoService;
        this.props = props;
        this.botAccounts = botAccounts;
        this.demos = demos;
        this.tokenService = tokenService;
        this.sessionService = sessionService;
        this.refreshCookie = refreshCookie;
    }

    @GetMapping("/api/demo")
    DemoOptions options() {
        return new DemoOptions(
            props.presets(),
            botAccounts.all().values().stream().map(bot -> new BotOption(bot.name(), bot.loves())).toList()
        );
    }

    @PostMapping("/api/demo")
    @ResponseStatus(HttpStatus.CREATED)
    DemoResponse start(@Valid @RequestBody DemoRequest request, HttpServletResponse response) {
        if (demos.countRunning() >= props.maxRunning()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, ErrorCode.TOO_MANY_DEMOS, "Too many demos are running");
        }

        StartedDemo started = demoService.start(request);
        TokenResponse token = tokenService.issueAccess(started.guest());

        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.create(sessionService.open(started.guest())));
        return new DemoResponse(token.accessToken(), token.expiresIn(), started.lanes().stream().map(Lane::getId).toList());
    }
}
