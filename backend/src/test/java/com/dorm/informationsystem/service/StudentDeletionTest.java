package com.dorm.informationsystem.service;

import com.dorm.informationsystem.entity.AppUser;
import com.dorm.informationsystem.entity.InstallmentStatus;
import com.dorm.informationsystem.entity.Student;
import com.dorm.informationsystem.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** The manager can delete a student who no longer lives in the dorm and owes no rent (right to erasure). */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class StudentDeletionTest {

    @Mock StudentRepository studentRepository;
    @Mock AppUserRepository userRepository;
    @Mock StudentFileParser fileParser;
    @Mock InvitationTokenRepository tokenRepository;
    @Mock ContractService contractService;
    @Mock ContractRepository contractRepository;
    @Mock RentInstallmentRepository installmentRepository;
    @Mock HousingRequestRepository housingRequestRepository;
    @Mock MaintenanceRequestRepository maintenanceRepository;
    @InjectMocks StudentService service;

    Student student;

    @BeforeEach
    void setUp() {
        AppUser user = new AppUser();
        user.setId(70L);
        student = new Student();
        student.setId(7L);
        student.setUser(user);
        when(studentRepository.findById(7L)).thenReturn(Optional.of(student));
        when(contractRepository.existsByStudentIdAndStatusIn(anyLong(), anyCollection())).thenReturn(false);
        when(contractRepository.existsByStudentIdAndStatusInAndEndDateGreaterThanEqual(anyLong(), anyCollection(), any()))
                .thenReturn(false);
        when(installmentRepository.existsByContractStudentIdAndStatus(anyLong(), any())).thenReturn(false);
    }

    private void assertNothingDeleted() {
        verify(studentRepository, never()).delete(any());
        verify(contractRepository, never()).deleteByStudentId(any());
        verify(installmentRepository, never()).deleteForStudent(any());
    }

    @Test
    void currentContractBlocksTheDeletion() {
        when(contractRepository.existsByStudentIdAndStatusIn(anyLong(), anyCollection())).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> service.delete(7L));
        assertNothingDeleted();
    }

    @Test
    void studentWhoStillLivesThereUntilAFutureMoveOutIsNotDeleted() {
        when(contractRepository.existsByStudentIdAndStatusInAndEndDateGreaterThanEqual(anyLong(), anyCollection(), any()))
                .thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> service.delete(7L));
        assertNothingDeleted();
    }

    @Test
    void unpaidRentBlocksTheDeletion() {
        when(installmentRepository.existsByContractStudentIdAndStatus(7L, InstallmentStatus.UNPAID)).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> service.delete(7L));
        assertNothingDeleted();
    }

    @Test
    void deletesEveryRecordOfTheStudent() {
        service.delete(7L);

        // children first, the student (and the account) last
        InOrder order = inOrder(housingRequestRepository, installmentRepository, contractRepository,
                maintenanceRepository, tokenRepository, studentRepository);
        order.verify(housingRequestRepository).removeAsRoommate(7L);
        order.verify(housingRequestRepository).deleteByStudentId(7L);
        order.verify(installmentRepository).deleteForStudent(7L);
        order.verify(contractRepository).unlinkTransfers(7L);
        order.verify(contractRepository).deleteByStudentId(7L);
        order.verify(maintenanceRepository).deleteByStudentId(7L);
        order.verify(tokenRepository).deleteAllByUserId(70L);
        order.verify(studentRepository).delete(student);
    }
}
