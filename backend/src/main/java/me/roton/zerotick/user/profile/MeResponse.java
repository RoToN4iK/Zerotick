package me.roton.zerotick.user.profile;

import me.roton.zerotick.user.Role;
import me.roton.zerotick.user.User;

public record MeResponse(Long id, String email, String displayName, Role role, String alias) {
    public static MeResponse from(User user, String alias) {
        return new MeResponse(user.getId(), user.getEmail(), user.getDisplayName(), user.getRole(), alias);
    }
}
