package me.roton.zerotick.user.admin;

import me.roton.zerotick.user.Role;
import me.roton.zerotick.user.UserRepository;
import me.roton.zerotick.user.UserService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
@EnableConfigurationProperties(AdminProperties.class)
public class AdminBootstrap implements ApplicationRunner {
    private final AdminProperties props;
    private final UserRepository users;
    private final UserService userService;

    public AdminBootstrap(AdminProperties props, UserRepository users, UserService userService) {
        this.props = props;
        this.users = users;
        this.userService = userService;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (!StringUtils.hasText(props.email()) || !StringUtils.hasText(props.password())) {
            return;
        }

        if (users.existsByEmail(UserService.normalizeEmail(props.email()))) {
            return;
        }

        userService.create(props.email(), props.password(), "Admin", Role.ADMIN);
    }
}
