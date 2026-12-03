package com.dorm.informationsystem.dto;

import com.dorm.informationsystem.entity.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AuthDtos {

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {}

    public record SessionInfo(Long userId, String email, Role role, String displayName) {}

    public record InviteInfo(String email, String fullName) {}

    public record TokenRequest(@NotBlank String token) {}

    public record AcceptInviteRequest(
            @NotBlank String token,
            @NotBlank @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters") String password) {}

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 72, message = "New password must be between 8 and 72 characters") String newPassword) {}
}