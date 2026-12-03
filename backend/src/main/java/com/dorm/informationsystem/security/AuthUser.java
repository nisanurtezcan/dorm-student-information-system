package com.dorm.informationsystem.security;

import com.dorm.informationsystem.entity.Role;

public record AuthUser(Long id, String email, Role role) {}