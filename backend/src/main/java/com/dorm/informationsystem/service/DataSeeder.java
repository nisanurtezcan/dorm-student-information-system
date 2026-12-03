package com.dorm.informationsystem.service;

import com.dorm.informationsystem.entity.AppUser;
import com.dorm.informationsystem.entity.Role;
import com.dorm.informationsystem.repository.AppUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Locale;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataSeeder implements ApplicationRunner {

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.seed.manager-email:}") private String managerEmail;
    @Value("${app.seed.manager-password:}") private String managerPassword;

    @Override
    public void run(ApplicationArguments args) {
        seed(Role.MANAGER, managerEmail, managerPassword);
    }

    private void seed(Role role, String rawEmail, String password) {
        if (rawEmail == null || rawEmail.isBlank() || password == null || password.isBlank()) return;
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(email)) return;
        if (password.length() < 8) {
            log.warn("{} account not created: the password must be at least 8 characters.", role);
            return;
        }
        AppUser u = new AppUser();
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode(password));
        u.setRole(role);
        u.setActivatedAt(LocalDateTime.now());
        userRepository.save(u);
        log.info("{} account created: {}", role, email);
    }
}