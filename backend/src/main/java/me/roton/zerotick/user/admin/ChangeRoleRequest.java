package me.roton.zerotick.user.admin;

import jakarta.validation.constraints.NotNull;
import me.roton.zerotick.user.Role;

public record ChangeRoleRequest(@NotNull Role role) {}
