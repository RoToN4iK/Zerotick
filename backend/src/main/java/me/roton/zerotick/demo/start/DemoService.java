package me.roton.zerotick.demo.start;

import me.roton.zerotick.demo.bot.BotAccounts;
import me.roton.zerotick.user.Role;
import me.roton.zerotick.user.User;
import me.roton.zerotick.user.UserService;
import me.roton.zerotick.wallet.WalletService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

@Service
@ConditionalOnBooleanProperty("zerotick.demo.enabled")
public class DemoService {
    private static final BigDecimal GIFT = new BigDecimal("8000");

    private final UserService userService;
    private final WalletService walletService;
    private final BotAccounts botAccounts;
    private final DemoRepository demos;
    private final DemoLanes demoLanes;

    public DemoService(
        UserService userService, WalletService walletService, BotAccounts botAccounts,
        DemoRepository demos, DemoLanes demoLanes
    ) {
        this.userService = userService;
        this.walletService = walletService;
        this.botAccounts = botAccounts;
        this.demos = demos;
        this.demoLanes = demoLanes;
    }

    @Transactional
    public StartedDemo start(DemoRequest request) {
        Set<Long> ids = botAccounts.idsOf(request.bots());
        User guest = createGuest();

        Demo saved = demos.save(new Demo(guest.getId(), ids));

        return new StartedDemo(guest, demoLanes.open(saved.getId(), request.lanes(), request.cars()));
    }

    private User createGuest() {
        String email = "guest-" + UUID.randomUUID() + "@guests.zerotick.invalid";
        User guest = userService.create(email, UUID.randomUUID().toString(), "Guest", Role.BUYER);
        walletService.adminDeposit(guest.getId(), GIFT);

        return guest;
    }
}
