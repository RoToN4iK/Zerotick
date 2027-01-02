package me.roton.zerotick.demo.bot;

import jakarta.annotation.PostConstruct;
import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.demo.bot.BotProperties.Bot;
import me.roton.zerotick.user.Role;
import me.roton.zerotick.user.User;
import me.roton.zerotick.user.UserRepository;
import me.roton.zerotick.user.UserService;
import me.roton.zerotick.wallet.WalletService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.*;

@Component
@ConditionalOnBooleanProperty("zerotick.demo.enabled")
@EnableConfigurationProperties(BotProperties.class)
public class BotAccounts {
    private final BotProperties props;
    private final UserRepository users;
    private final UserService userService;
    private final WalletService walletService;
    private final TransactionTemplate transaction;

    private final Map<Long, Bot> bots = new LinkedHashMap<>();

    public BotAccounts(
        BotProperties props, UserRepository users, UserService userService,
        WalletService walletService, TransactionTemplate transaction
    ) {
        this.props = props;
        this.users = users;
        this.userService = userService;
        this.walletService = walletService;
        this.transaction = transaction;
    }

    @PostConstruct
    void open() {
        for (Bot bot : props.bots()) {
            String email = UserService.normalizeEmail(bot.name() + "@bots.zerotick.invalid");
            User user = users.findByEmail(email).orElseGet(() -> transaction.execute(status -> create(bot, email)));

            bots.put(user.getId(), bot);
        }
    }

    public Map<Long, Bot> all() {
        return Collections.unmodifiableMap(bots);
    }

    public Set<Long> idsOf(Set<String> names) {
        Set<Long> ids = new HashSet<>();
        bots.forEach((id, bot) -> {
            if (names.contains(bot.name())) {
                ids.add(id);
            }
        });

        if (ids.size() != names.size()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED, "Unknown bot");
        }

        return ids;
    }

    private User create(Bot bot, String email) {
        User user = userService.create(email, UUID.randomUUID().toString(), bot.name(), Role.BUYER);
        walletService.adminDeposit(user.getId(), props.deposit());

        return user;
    }
}
