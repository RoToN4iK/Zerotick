package me.roton.zerotick.user.admin;

import jakarta.validation.Valid;
import me.roton.zerotick.user.User;
import me.roton.zerotick.user.UserService;
import me.roton.zerotick.user.profile.UserResponse;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AdminUserController {
    private final UserService userService;

    public AdminUserController(UserService userService) {
        this.userService = userService;
    }

    @PatchMapping("/api/admin/users/{id}/role")
    UserResponse changeRole(@PathVariable Long id, @Valid @RequestBody ChangeRoleRequest request) {
        User user = userService.changeRole(id, request.role());

        return UserResponse.from(user);
    }
}
