package com.dorm.informationsystem.service;

import com.dorm.informationsystem.entity.*;
import com.dorm.informationsystem.repository.ContractRepository;
import com.dorm.informationsystem.repository.RentInstallmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

/** Rent per calendar month (daily rate = monthly rent / 30) and undoing a payment. No database needed. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class InstallmentServiceTest {

    @Mock RentInstallmentRepository repository;
    @Mock ContractRepository contractRepository;

    InstallmentService service;

    @BeforeEach
    void setUp() {
        service = new InstallmentService(repository, contractRepository);
        ReflectionTestUtils.setField(service, "rentDueDay", 10);
    }

    // ---------- helpers ----------

    private static LocalDate d(String iso) {
        return LocalDate.parse(iso);
    }

    private static void assertMoney(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual), "expected " + expected + " but was " + actual);
    }

    private static Contract contract(long id, String start, String end, String rent, ContractStatus status) {
        Building b = new Building();
        b.setName("B1");
        Room room = new Room();
        room.setBuilding(b);
        room.setRoomNumber("101A");
        Student s = new Student();
        s.setFirstName("Test");
        s.setLastName("Student");
        Contract c = new Contract();
        c.setId(id);
        c.setStudent(s);
        c.setRoom(room);
        c.setStartDate(d(start));
        c.setEndDate(d(end));
        c.setMonthlyRent(new BigDecimal(rent));
        c.setStatus(status);
        return c;
    }

    private static RentInstallment installment(long id, Contract c, String from, String to, String amount,
                                               InstallmentStatus status) {
        RentInstallment i = new RentInstallment();
        i.setId(id);
        i.setContract(c);
        i.setPeriodStart(d(from));
        i.setPeriodEnd(d(to));
        i.setDueDate(d(from));
        i.setAmount(new BigDecimal(amount));
        i.setStatus(status);
        if (status == InstallmentStatus.PAID) {
            i.setPaidAt(LocalDate.now());
            i.setPaidBy("Test Student");
            i.setMethod(PaymentMethod.values()[0]);
            i.setReceivedBy("manager@dorm.local");
        }
        return i;
    }

    @SuppressWarnings("unchecked")
    private List<RentInstallment> generated(Contract c) {
        ArgumentCaptor<List<RentInstallment>> captor = ArgumentCaptor.forClass(List.class);
        service.generate(c);
        verify(repository).saveAll(captor.capture());
        return captor.getValue();
    }

    // ---------- partial months ----------

    @Test
    void partOfMonthUsesThirtyDayRateAndCountsBothEnds() {
        BigDecimal r300 = new BigDecimal("300");
        BigDecimal r250 = new BigDecimal("250");
        assertMoney("250.00", InstallmentService.partOfMonth(r300, d("2027-03-01"), d("2027-03-25")));
        assertMoney("210.00", InstallmentService.partOfMonth(r300, d("2026-11-10"), d("2026-11-30")));
        assertMoney("225.00", InstallmentService.partOfMonth(r250, d("2027-02-02"), d("2027-02-28")));
        assertMoney("58.33", InstallmentService.partOfMonth(r250, d("2027-01-25"), d("2027-01-31")));
        assertMoney("8.33", InstallmentService.partOfMonth(r250, d("2027-02-01"), d("2027-02-01")));
        assertMoney("200.00", InstallmentService.partOfMonth(r300, d("2028-02-10"), d("2028-02-29")));
    }

    @Test
    void generateChargesPartialFirstAndLastMonthByDays() {
        List<RentInstallment> list = generated(contract(1, "2026-11-10", "2027-02-20", "300", ContractStatus.ACTIVE));
        assertEquals(4, list.size());
        assertMoney("210.00", list.get(0).getAmount());
        assertMoney("300", list.get(1).getAmount());
        assertMoney("300", list.get(2).getAmount());
        assertMoney("200.00", list.get(3).getAmount());
        assertEquals(d("2026-11-30"), list.get(0).getPeriodEnd());
        assertEquals(d("2027-02-01"), list.get(3).getPeriodStart());
        assertEquals(d("2027-02-20"), list.get(3).getPeriodEnd());
    }

    @Test
    void stayInsideOneMonthIsOneInstallment() {
        List<RentInstallment> list = generated(contract(1, "2027-05-07", "2027-05-20", "300", ContractStatus.ACTIVE));
        assertEquals(1, list.size());
        assertMoney("140.00", list.get(0).getAmount());
    }

    @Test
    void februaryAndLeapYearMonths() {
        List<RentInstallment> feb = generated(contract(1, "2027-02-02", "2027-03-31", "250", ContractStatus.ACTIVE));
        assertMoney("225.00", feb.get(0).getAmount()); // Feb 2 - 28 = 27 days
        assertMoney("250", feb.get(1).getAmount());     // March complete

        reset(repository);
        List<RentInstallment> leap = generated(contract(2, "2028-02-01", "2028-03-31", "300", ContractStatus.ACTIVE));
        assertEquals(2, leap.size());
        assertMoney("300", leap.get(0).getAmount());    // Feb 1 - 29 is a full month
        assertEquals(d("2028-02-29"), leap.get(0).getPeriodEnd());
    }

    // ---------- termination ----------

    @Test
    void terminationShortensTheUnpaidMonthThatContainsTheMoveOutDay() {
        // the month of a room move stays on the old contract; a later move-out in that month must shorten it
        Contract old = contract(1, "2027-01-10", "2027-03-15", "300", ContractStatus.TRANSFERRED);
        RentInstallment march = installment(11, old, "2027-03-01", "2027-03-31", "300", InstallmentStatus.UNPAID);
        when(repository.findByContractIdAndStatus(1L, InstallmentStatus.UNPAID)).thenReturn(List.of(march));

        service.cancelUnpaidAfter(old, d("2027-03-25"));

        assertEquals(d("2027-03-25"), march.getPeriodEnd());
        assertMoney("250.00", march.getAmount());
        assertEquals(InstallmentStatus.UNPAID, march.getStatus());
    }

    @Test
    void moveOutOnLastDayOfMonthKeepsFullMonth() {
        Contract c = contract(1, "2027-01-01", "2027-04-30", "250", ContractStatus.TERMINATED);
        RentInstallment jan = installment(11, c, "2027-01-01", "2027-01-31", "250", InstallmentStatus.UNPAID);
        RentInstallment feb = installment(12, c, "2027-02-01", "2027-02-28", "250", InstallmentStatus.UNPAID);
        when(repository.findByContractIdAndPeriodStartAfterAndStatus(1L, d("2027-01-31"), InstallmentStatus.UNPAID))
                .thenReturn(List.of(feb));
        when(repository.findByContractIdAndStatus(1L, InstallmentStatus.UNPAID)).thenReturn(List.of(jan));

        service.cancelUnpaidAfter(c, d("2027-01-31"));

        assertMoney("250", jan.getAmount());
        assertEquals(InstallmentStatus.CANCELLED, feb.getStatus());
    }

    // ---------- undoing a payment ----------

    @Test
    void undoOnCancelledContractCancelsTheInstallment() {
        Contract c = contract(1, "2027-02-01", "2027-05-31", "300", ContractStatus.CANCELLED);
        RentInstallment feb = installment(11, c, "2027-02-01", "2027-02-28", "300", InstallmentStatus.PAID);
        when(repository.findDetailed(11L)).thenReturn(Optional.of(feb));

        service.unpay(11L);

        assertEquals(InstallmentStatus.CANCELLED, feb.getStatus());
        assertNull(feb.getPaidAt());
    }

    @Test
    void undoAfterEarlyMoveOutChargesOnlyDaysStayed() {
        Contract c = contract(1, "2027-01-01", "2027-02-10", "300", ContractStatus.TERMINATED);
        RentInstallment feb = installment(11, c, "2027-02-01", "2027-02-28", "300", InstallmentStatus.PAID);
        when(repository.findDetailed(11L)).thenReturn(Optional.of(feb));

        service.unpay(11L);

        assertEquals(InstallmentStatus.UNPAID, feb.getStatus());
        assertEquals(d("2027-02-10"), feb.getPeriodEnd());
        assertMoney("100.00", feb.getAmount());
    }

    @Test
    void undoAfterEarlyMoveOutCancelsAPeriodAfterTheStay() {
        Contract c = contract(1, "2027-01-01", "2027-02-10", "300", ContractStatus.TERMINATED);
        RentInstallment mar = installment(12, c, "2027-03-01", "2027-03-31", "300", InstallmentStatus.PAID);
        when(repository.findDetailed(12L)).thenReturn(Optional.of(mar));

        service.unpay(12L);

        assertEquals(InstallmentStatus.CANCELLED, mar.getStatus());
    }

    @Test
    void undoOnTransferredContractFollowsTheStayIntoTheNextRoom() {
        Contract old = contract(1, "2027-01-10", "2027-03-15", "300", ContractStatus.TRANSFERRED);
        Contract next = contract(2, "2027-03-16", "2027-03-25", "300", ContractStatus.TERMINATED);
        next.setTransferredFromId(1L);
        RentInstallment march = installment(11, old, "2027-03-01", "2027-03-31", "300", InstallmentStatus.PAID);
        when(repository.findDetailed(11L)).thenReturn(Optional.of(march));
        when(contractRepository.findByTransferredFromId(1L)).thenReturn(List.of(next));

        service.unpay(11L);

        assertEquals(InstallmentStatus.UNPAID, march.getStatus());
        assertEquals(d("2027-03-25"), march.getPeriodEnd());
        assertMoney("250.00", march.getAmount());
    }

    @Test
    void undoOnActiveContractKeepsTheAmount() {
        Contract c = contract(1, "2027-01-01", "2027-06-30", "300", ContractStatus.ACTIVE);
        RentInstallment feb = installment(11, c, "2027-02-01", "2027-02-28", "300", InstallmentStatus.PAID);
        when(repository.findDetailed(11L)).thenReturn(Optional.of(feb));

        service.unpay(11L);

        assertEquals(InstallmentStatus.UNPAID, feb.getStatus());
        assertEquals(d("2027-02-28"), feb.getPeriodEnd());
        assertMoney("300", feb.getAmount());
        verify(repository, never()).saveAll(anyList());
    }
}
