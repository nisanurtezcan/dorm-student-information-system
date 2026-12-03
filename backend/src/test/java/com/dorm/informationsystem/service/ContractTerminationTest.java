package com.dorm.informationsystem.service;

import com.dorm.informationsystem.entity.*;
import com.dorm.informationsystem.repository.ContractRepository;
import com.dorm.informationsystem.repository.HousingRequestRepository;
import com.dorm.informationsystem.repository.RoomRepository;
import com.dorm.informationsystem.repository.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Terminating a stay, also one that room transfers split into several contracts. No database needed. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ContractTerminationTest {

    @Mock ContractRepository contractRepository;
    @Mock StudentRepository studentRepository;
    @Mock RoomRepository roomRepository;
    @Mock HousingRequestRepository housingRequestRepository;
    @Mock InstallmentService installmentService;

    ContractService service;
    Student student;

    @BeforeEach
    void setUp() {
        service = new ContractService(contractRepository, studentRepository, roomRepository,
                housingRequestRepository, installmentService);
        student = new Student();
        student.setId(7L);
        student.setFirstName("Ahmet");
        student.setLastName("Celik");
        student.setGender(Gender.MALE);
        student.setStatus(StudentStatus.ACTIVE);
    }

    private static LocalDate d(String iso) {
        return LocalDate.parse(iso);
    }

    private Contract contract(long id, String room, String start, String end, ContractStatus status, Long from) {
        Building b = new Building();
        b.setName("B1");
        RoomType type = new RoomType();
        type.setName("Double");
        Room r = new Room();
        r.setBuilding(b);
        r.setRoomNumber(room);
        r.setCapacity(2);
        r.setRoomType(type);
        Contract c = new Contract();
        c.setId(id);
        c.setStudent(student);
        c.setRoom(r);
        c.setStartDate(d(start));
        c.setEndDate(d(end));
        c.setMonthlyRent(new BigDecimal("300"));
        c.setDepositAmount(new BigDecimal("300"));
        c.setOccupancyLevel(2);
        c.setStatus(status);
        c.setTransferredFromId(from);
        when(contractRepository.findById(id)).thenReturn(Optional.of(c));
        return c;
    }

    // Future dates, so the student's status is not touched unless the stay is cancelled
    private Contract old;
    private Contract next;

    private void transferChain() {
        old = contract(1, "102A", "2030-01-10", "2030-03-15", ContractStatus.TRANSFERRED, null);
        next = contract(2, "103A", "2030-03-16", "2030-05-20", ContractStatus.ACTIVE, 1L);
    }

    @Test
    void moveOutAfterTransferEndsTheNewContractAndShortensTheMonthOnTheOldOne() {
        transferChain();
        service.terminate(2L, d("2030-03-25"));

        assertEquals(ContractStatus.TERMINATED, next.getStatus());
        assertEquals(d("2030-03-25"), next.getEndDate());
        assertEquals(ContractStatus.TRANSFERRED, old.getStatus());
        assertEquals(d("2030-03-15"), old.getEndDate());
        // the March installment sits on the old contract, so it must be checked too
        verify(installmentService).cancelUnpaidAfter(old, d("2030-03-25"));
        verify(installmentService).cancelUnpaidAfter(next, d("2030-03-25"));
        assertEquals(StudentStatus.ACTIVE, student.getStatus());
    }

    @Test
    void moveOutOnTheMoveDayIsAOneDayStayNotACancellation() {
        transferChain();
        service.terminate(2L, d("2030-03-16"));

        assertEquals(ContractStatus.TERMINATED, next.getStatus());
        assertEquals(d("2030-03-16"), next.getStartDate());
        assertEquals(d("2030-03-16"), next.getEndDate());
        assertEquals(ContractStatus.TRANSFERRED, old.getStatus());
        verify(installmentService).cancelUnpaidAfter(old, d("2030-03-16"));
    }

    @Test
    void moveOutBeforeAPlannedMoveEndsTheStayInTheOldRoom() {
        transferChain();
        service.terminate(2L, d("2030-03-10"));

        assertEquals(ContractStatus.TERMINATED, old.getStatus());
        assertEquals(d("2030-03-10"), old.getEndDate());
        assertEquals(ContractStatus.CANCELLED, next.getStatus());
        verify(installmentService).cancelUnpaidAfter(old, d("2030-03-10"));
        verify(installmentService).cancelAllUnpaid(next);
    }

    @Test
    void moveOutBeforeTheFirstStartCancelsTheWholeStayAndStudentIsProspectAgain() {
        transferChain();
        service.terminate(2L, d("2030-01-05"));

        assertEquals(ContractStatus.CANCELLED, old.getStatus());
        assertEquals(ContractStatus.CANCELLED, next.getStatus());
        verify(installmentService).cancelAllUnpaid(old);
        verify(installmentService).cancelAllUnpaid(next);
        assertEquals(StudentStatus.PROSPECT, student.getStatus());
    }

    @Test
    void cancelledBeforeMoveInButLivedHereBeforeMeansFormer() {
        Contract c = contract(3, "104A", "2030-02-01", "2030-05-31", ContractStatus.ACTIVE, null);
        Contract earlier = contract(4, "104A", "2020-02-01", "2020-05-31", ContractStatus.COMPLETED, null);
        when(contractRepository.findStartedByStudent(eq(7L), any(), anyCollection())).thenReturn(List.of(earlier));

        service.terminate(3L, d("2030-01-20"));

        assertEquals(ContractStatus.CANCELLED, c.getStatus());
        assertEquals(StudentStatus.FORMER, student.getStatus());
    }

    @Test
    void anotherCurrentContractKeepsTheStudentActive() {
        contract(3, "104A", "2030-02-01", "2030-05-31", ContractStatus.ACTIVE, null);
        when(contractRepository.existsByStudentIdAndStatusInAndEndDateGreaterThanEqual(eq(7L), anyCollection(), any()))
                .thenReturn(true);

        service.terminate(3L, d("2030-01-20"));

        assertEquals(StudentStatus.ACTIVE, student.getStatus());
    }

    @Test
    void moveOutInThePastMakesTheStudentFormer() {
        Contract c = contract(5, "101A", "2020-01-01", "2020-06-30", ContractStatus.ACTIVE, null);
        when(contractRepository.findStartedByStudent(eq(7L), any(), anyCollection())).thenReturn(List.of(c));

        service.terminate(5L, d("2020-03-10"));

        assertEquals(ContractStatus.TERMINATED, c.getStatus());
        assertEquals(StudentStatus.FORMER, student.getStatus());
    }

    @Test
    void moveOutAfterTheEndDateIsRejected() {
        Contract c = contract(6, "101A", "2030-01-01", "2030-04-30", ContractStatus.ACTIVE, null);

        assertThrows(IllegalArgumentException.class, () -> service.terminate(6L, d("2030-05-01")));
        assertEquals(ContractStatus.ACTIVE, c.getStatus());
        verifyNoInteractions(installmentService);
    }

    @Test
    void anOldTransferredContractCannotBeTerminatedDirectly() {
        transferChain();
        assertThrows(IllegalArgumentException.class, () -> service.terminate(1L, d("2030-02-01")));
    }
}
