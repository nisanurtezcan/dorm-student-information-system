package com.dorm.informationsystem.service;

import com.dorm.informationsystem.dto.AuthDtos.SessionInfo;
import com.dorm.informationsystem.entity.*;
import com.dorm.informationsystem.exception.AuthExceptions;
import com.dorm.informationsystem.repository.AppUserRepository;
import com.dorm.informationsystem.repository.ContractRepository;
import com.dorm.informationsystem.repository.HousingRequestRepository;
import com.dorm.informationsystem.repository.StudentRepository;
import com.dorm.informationsystem.security.JwtService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;

@Service
@RequiredArgsConstructor
public class AuthService {

    public record LoginResult(AppUser user, String token) {}

    private final AppUserRepository userRepository;
    private final StudentRepository studentRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final ContractRepository contractRepository;
    private final HousingRequestRepository housingRequestRepository;

    @Value("${app.student-access-days:30}")
    private int studentAccessDays;

    private String dummyHash;

    @PostConstruct
    void init() {
        // Compare a hash even when the user does not exist, so the response time does not reveal which emails exist
        dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    public LoginResult login(String rawEmail, String password) {
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);

        AppUser user = userRepository.findByEmail(email).orElse(null);
        boolean valid;
        if (user == null || user.getPasswordHash() == null) {
            passwordEncoder.matches(password, dummyHash);
            valid = false;
        } else {
            valid = passwordEncoder.matches(password, user.getPasswordHash());
        }

        if (!valid) {
            throw new AuthExceptions.InvalidCredentials(); // the reason is not revealed
        }
        // checked only after a correct password, so a stranger learns nothing about the account
        if (!hasAccess(user)) {
            throw new AuthExceptions.AccessEnded();
        }
        return new LoginResult(user, jwtService.create(user));
    }

    /**
     * A manager can always sign in. A student can sign in while they have an active or draft contract or a
     * pending housing request, and after that for studentAccessDays (30) days, counted from the end of the
     * last stay or from the account activation, whichever is later. The records are not deleted.
     */
    public boolean hasAccess(AppUser user) {
        if (user.getRole() != Role.STUDENT) return true;
        Student s = studentRepository.findByUserId(user.getId()).orElse(null);
        if (s == null) return true;

        if (contractRepository.existsByStudentIdAndStatusIn(s.getId(), List.of(ContractStatus.DRAFT, ContractStatus.ACTIVE))) {
            return true;
        }
        if (housingRequestRepository.existsByStudentIdAndStatus(s.getId(), RequestStatus.PENDING)) {
            return true;
        }

        // the later of: the end of the last stay, the account activation
        LocalDate since = null;
        if (user.getActivatedAt() != null) since = user.getActivatedAt().toLocalDate();
        LocalDate lastStayEnd = contractRepository.findLastEndDate(s.getId(), List.of(
                ContractStatus.COMPLETED, ContractStatus.TERMINATED, ContractStatus.TRANSFERRED));
        if (lastStayEnd != null && (since == null || lastStayEnd.isAfter(since))) since = lastStayEnd;
        if (since == null) return true;

        LocalDate lastDay = since.plusDays(studentAccessDays);
        return !LocalDate.now().isAfter(lastDay);
    }

    @Transactional
    public LoginResult changePassword(Long userId, String currentPassword, String newPassword) {
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("User not found."));
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new IllegalArgumentException("The current password is incorrect.");
        }
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new IllegalArgumentException("The new password cannot be the same as the old one.");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setTokenVersion(user.getTokenVersion() + 1); // sessions on other devices end
        return new LoginResult(user, jwtService.create(user));
    }

    /** A new token version makes every token issued before invalid (the JWT filter compares it). */
    @Transactional
    public void logout(Long userId) {
        AppUser user = userRepository.findById(userId).orElse(null);
        if (user != null) user.setTokenVersion(user.getTokenVersion() + 1);
    }

    @Transactional(readOnly = true)
    public SessionInfo sessionInfo(Long userId) {
        return sessionInfo(userRepository.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("User not found.")));
    }

    public SessionInfo sessionInfo(AppUser u) {
        // a student is shown by name, the manager by email
        Student s = studentRepository.findByUserId(u.getId()).orElse(null);
        String name = s != null ? s.getFirstName() + " " + s.getLastName() : u.getEmail();
        return new SessionInfo(u.getId(), u.getEmail(), u.getRole(), name);
    }
}