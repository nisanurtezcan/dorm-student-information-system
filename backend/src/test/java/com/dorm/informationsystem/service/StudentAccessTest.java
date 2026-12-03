package com.dorm.informationsystem.service;

import com.dorm.informationsystem.entity.*;
import com.dorm.informationsystem.repository.AppUserRepository;
import com.dorm.informationsystem.repository.ContractRepository;
import com.dorm.informationsystem.repository.HousingRequestRepository;
import com.dorm.informationsystem.repository.StudentRepository;
import com.dorm.informationsystem.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

/**
 * Supervisor-approved rule: a student without an active or draft contract (and without a pending
 * housing request) can sign in for 30 days after the last stay ends or after account activation.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class StudentAccessTest {

    @Mock AppUserRepository userRepository;
    @Mock StudentRepository studentRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock JwtService jwtService;
    @Mock ContractRepository contractRepository;
    @Mock HousingRequestRepository housingRequestRepository;
    @InjectMocks AuthService service;

    AppUser user;
    final LocalDate today = LocalDate.now();

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "studentAccessDays", 30);
        user = new AppUser();
        user.setId(1L);
        user.setRole(Role.STUDENT);
        user.setActivatedAt(LocalDateTime.now().minusYears(1)); // activated long ago
        Student s = new Student();
        s.setId(7L);
        s.setUser(user);
        when(studentRepository.findByUserId(1L)).thenReturn(Optional.of(s));
        // default: no current contract, no pending request, no earlier stay
        when(contractRepository.existsByStudentIdAndStatusIn(anyLong(), anyCollection())).thenReturn(false);
        when(housingRequestRepository.existsByStudentIdAndStatus(anyLong(), any())).thenReturn(false);
        when(contractRepository.findLastEndDate(anyLong(), anyCollection())).thenReturn(null);
    }

    private void lastStayEnded(int daysAgo) {
        when(contractRepository.findLastEndDate(anyLong(), anyCollection())).thenReturn(today.minusDays(daysAgo));
    }

    @Test
    void managerAlwaysHasAccess() {
        user.setRole(Role.MANAGER);
        assertTrue(service.hasAccess(user));
    }

    @Test
    void activeOrDraftContractGivesAccess() {
        lastStayEnded(400);
        when(contractRepository.existsByStudentIdAndStatusIn(anyLong(), anyCollection())).thenReturn(true);
        assertTrue(service.hasAccess(user));
    }

    @Test
    void pendingHousingRequestGivesAccess() {
        lastStayEnded(400);
        when(housingRequestRepository.existsByStudentIdAndStatus(7L, RequestStatus.PENDING)).thenReturn(true);
        assertTrue(service.hasAccess(user));
    }

    @Test
    void accessLasts30DaysAfterTheLastStay() {
        lastStayEnded(30);
        assertTrue(service.hasAccess(user));
    }

    @Test
    void accessEndsOnDay31AfterTheLastStay() {
        lastStayEnded(31);
        assertFalse(service.hasAccess(user));
    }

    @Test
    void newStudentWithoutContractHas30DaysAfterActivation() {
        user.setActivatedAt(LocalDateTime.now().minusDays(10));
        assertTrue(service.hasAccess(user));

        user.setActivatedAt(LocalDateTime.now().minusDays(31));
        assertFalse(service.hasAccess(user));
    }

    @Test
    void aLaterActivationStartsANewPeriod() {
        // the last stay ended long ago, but the account was activated again (reset) 5 days ago
        lastStayEnded(200);
        user.setActivatedAt(LocalDateTime.now().minusDays(5));
        assertTrue(service.hasAccess(user));
    }
}
