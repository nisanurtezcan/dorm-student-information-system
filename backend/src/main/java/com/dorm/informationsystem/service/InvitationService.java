package com.dorm.informationsystem.service;

import com.dorm.informationsystem.dto.AuthDtos.InviteInfo;
import com.dorm.informationsystem.dto.StudentDtos.InviteFailure;
import com.dorm.informationsystem.dto.StudentDtos.InviteResult;
import com.dorm.informationsystem.entity.AppUser;
import com.dorm.informationsystem.entity.InvitationToken;
import com.dorm.informationsystem.entity.Student;
import com.dorm.informationsystem.repository.AppUserRepository;
import com.dorm.informationsystem.repository.InvitationTokenRepository;
import com.dorm.informationsystem.repository.StudentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class InvitationService {

    private static final String INVALID = "This invitation link is invalid, already used or expired.";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final StudentRepository studentRepository;
    private final AppUserRepository userRepository;
    private final InvitationTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    @Value("${app.frontend-url}")
    private String frontendUrl;

    @Value("${app.invitation-days:7}")
    private long validDays;

    /** Sends invitation emails. Each student is tried separately, so one failure does not stop the others. */
    public InviteResult invite(List<Long> studentIds) {
        List<Student> students = studentRepository.findAllByIdIn(studentIds);
        List<InviteFailure> failures = new ArrayList<>();
        int sent = 0;

        for (Student s : students) {
            String name = s.getFirstName() + " " + s.getLastName();
            AppUser user = s.getUser();

            if (user.getActivatedAt() != null) {
                failures.add(new InviteFailure(s.getId(), name, "The account is already active."));
                continue;
            }
            try {
                String rawToken = newToken();
                tokenRepository.deleteUnusedByUserId(user.getId()); // older links stop working
                tokenRepository.save(new InvitationToken(user, hash(rawToken),
                        LocalDateTime.now().plusDays(validDays)));

                emailService.sendInvitation(user.getEmail(), s.getFirstName(),
                        frontendUrl + "/set-password#token=" + rawToken, validDays);

                user.setInvitedAt(LocalDateTime.now());
                userRepository.save(user);
                sent++;
            } catch (Exception e) {
                log.warn("Invitation could not be sent: {}", user.getEmail(), e);
                failures.add(new InviteFailure(s.getId(), name, "The email could not be sent: " + e.getMessage()));
            }
        }
        return new InviteResult(sent, failures);
    }

    @Transactional(readOnly = true)
    public InviteInfo check(String rawToken) {
        AppUser user = validToken(rawToken).getUser();
        Student s = studentRepository.findByUserId(user.getId()).orElse(null);
        String name = s != null ? s.getFirstName() + " " + s.getLastName() : user.getEmail();
        return new InviteInfo(user.getEmail(), name);
    }

    @Transactional
    public void accept(String rawToken, String password) {
        InvitationToken token = validToken(rawToken);
        AppUser user = token.getUser();
        LocalDateTime now = LocalDateTime.now();

        user.setPasswordHash(passwordEncoder.encode(password));
        user.setActivatedAt(now);
        token.setUsedAt(now); // single use
    }

    private InvitationToken validToken(String rawToken) {
        InvitationToken token = tokenRepository.findByTokenHash(hash(rawToken))
                .orElseThrow(() -> new IllegalArgumentException(INVALID));
        if (token.getUsedAt() != null || token.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException(INVALID);
        }
        return token;
    }

    private String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String rawToken) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}