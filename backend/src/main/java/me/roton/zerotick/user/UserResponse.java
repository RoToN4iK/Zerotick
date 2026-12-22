package me.roton.zerotick.user;


public record UserResponse(Long id, String email, String displayName, Role role) {
    static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getDisplayName(), user.getRole());
    }
}
