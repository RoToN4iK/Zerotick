package me.roton.zerotick.user.profile;

import me.roton.zerotick.user.Role;
import me.roton.zerotick.user.User;

public record UserResponse(Long id, String email, String displayName, Role role) {
    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getDisplayName(), user.getRole());
    }
}
