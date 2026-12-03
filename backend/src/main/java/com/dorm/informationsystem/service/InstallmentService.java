package com.dorm.informationsystem.service;

import com.dorm.informationsystem.dto.InstallmentDtos.*;
import com.dorm.informationsystem.entity.Contract;
import com.dorm.informationsystem.entity.ContractStatus;
import com.dorm.informationsystem.entity.InstallmentStatus;
import com.dorm.informationsystem.entity.RentInstallment;
import com.dorm.informationsystem.entity.Room;
import com.dorm.informationsystem.repository.ContractRepository;
import com.dorm.informationsystem.repository.RentInstallmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
public class InstallmentService {

    private static final int MAX_INSTALLMENTS = 60;

    private final RentInstallmentRepository repository;
    private final ContractRepository contractRepository;

    @Value("${app.rent-due-day:10}")
    private int rentDueDay;

    // ---------- creating, terminating, moving ----------

    /**
     * Creates one installment per calendar month for a signed contract (does nothing if they already exist).
     * Start date and end date (the student's last day) both count as days of stay. Periods never overlap:
     *  - a complete calendar month: monthly rent
     *  - a partial month (first month, last month, or a stay inside one month): days stayed x daily rate,
     *    daily rate = monthly rent / 30
     * Example, 300/month, Nov 10 - Feb 20: Nov 21 days = 210, Dec 300, Jan 300, Feb 20 days = 200.
     */
    @Transactional
    public void generate(Contract c) {
        if (repository.existsByContractId(c.getId())) return;

        List<RentInstallment> list = new ArrayList<>();
        LocalDate start = c.getStartDate();
        while (!start.isAfter(c.getEndDate()) && list.size() < MAX_INSTALLMENTS) {
            LocalDate monthEnd = start.withDayOfMonth(start.lengthOfMonth());
            LocalDate end = monthEnd.isAfter(c.getEndDate()) ? c.getEndDate() : monthEnd;

            boolean fullMonth = start.getDayOfMonth() == 1 && end.equals(monthEnd);
            BigDecimal amount = fullMonth ? c.getMonthlyRent() : partOfMonth(c.getMonthlyRent(), start, end);

            RentInstallment i = new RentInstallment();
            i.setContract(c);
            i.setPeriodStart(start);
            i.setPeriodEnd(end);
            i.setDueDate(dueDate(start));
            i.setAmount(amount);
            list.add(i);
            start = end.plusDays(1);
        }
        repository.saveAll(list);
    }

    /** Rent for a partial month: days from..to (both included) x daily rate, daily rate = monthly rent / 30. */
    public static BigDecimal partOfMonth(BigDecimal monthlyRent, LocalDate from, LocalDate to) {
        long days = java.time.temporal.ChronoUnit.DAYS.between(from, to) + 1;
        return monthlyRent.multiply(BigDecimal.valueOf(days))
                .divide(BigDecimal.valueOf(30), 2, RoundingMode.HALF_UP);
    }

    /**
     * Termination: unpaid installments that start after the last day are cancelled. The unpaid period that
     * contains the last day is shortened and charged by days stayed. A paid period is left as it is
     * (a refund is handled by the manager).
     */
    @Transactional
    public void cancelUnpaidAfter(Contract c, LocalDate date) {
        for (RentInstallment i : repository.findByContractIdAndPeriodStartAfterAndStatus(c.getId(), date, InstallmentStatus.UNPAID)) {
            i.setStatus(InstallmentStatus.CANCELLED);
        }

        for (RentInstallment i : repository.findByContractIdAndStatus(c.getId(), InstallmentStatus.UNPAID)) {
            boolean containsDate = !i.getPeriodStart().isAfter(date) && i.getPeriodEnd().isAfter(date);
            if (containsDate) {
                i.setPeriodEnd(date);
                i.setAmount(partOfMonth(c.getMonthlyRent(), i.getPeriodStart(), date));
            }
        }
    }

    /** Contract cancelled before the stay began: every unpaid installment is cancelled (paid ones stay for refund). */
    @Transactional
    public void cancelAllUnpaid(Contract c) {
        for (RentInstallment i : repository.findByContractIdAndStatus(c.getId(), InstallmentStatus.UNPAID)) {
            i.setStatus(InstallmentStatus.CANCELLED);
        }
    }

    /** Room transfer: the installments that start on or after the move day belong to the new contract. */
    @Transactional
    public void moveFrom(Contract old, Contract next, LocalDate date) {
        for (RentInstallment i : repository.findByContractIdAndPeriodStartGreaterThanEqual(old.getId(), date)) {
            i.setContract(next);
        }
    }

    // ---------- okuma ----------

    @Transactional(readOnly = true)
    public List<InstallmentResponse> listForStudent(Long studentId, boolean staffView) {
        LocalDate today = LocalDate.now();
        List<InstallmentResponse> result = new ArrayList<>();
        for (RentInstallment i : repository.findByStudent(studentId)) {
            result.add(toResponse(i, today, staffView));
        }
        return result;
    }

    // ---------- payments ----------

    @Transactional
    public InstallmentResponse pay(Long id, PayRequest req, String actor) {
        RentInstallment i = find(id);
        if (i.getStatus() == InstallmentStatus.PAID) {
            throw new IllegalArgumentException("This installment is already marked as paid.");
        }
        if (i.getStatus() == InstallmentStatus.CANCELLED) {
            throw new IllegalArgumentException("This installment was cancelled.");
        }
        LocalDate today = LocalDate.now();
        LocalDate paidAt = req.paidAt() != null ? req.paidAt() : today;
        if (paidAt.isAfter(today)) {
            throw new IllegalArgumentException("Payment date cannot be in the future.");
        }
        i.setStatus(InstallmentStatus.PAID);
        i.setPaidAt(paidAt);
        i.setPaidBy(req.paidBy().trim());
        i.setMethod(req.method());
        i.setNote(req.note() == null || req.note().isBlank() ? null : req.note().trim());
        i.setReceivedBy(actor);

        return toResponse(i, today, true);
    }

    /** Undoes a payment that was marked by mistake (manager only). */
    @Transactional
    public InstallmentResponse unpay(Long id) {
        RentInstallment i = find(id);
        if (i.getStatus() != InstallmentStatus.PAID) {
            throw new IllegalArgumentException("Only a paid installment can be undone.");
        }
        String paidBy = i.getPaidBy();

        i.setStatus(InstallmentStatus.UNPAID);
        i.setPaidAt(null);
        i.setPaidBy(null);
        i.setMethod(null);
        i.setNote(null);
        i.setReceivedBy(null);
        applyContractState(i);

        return toResponse(i, LocalDate.now(), true);
    }

    /**
     * A paid installment is never changed by a cancellation or termination (refunds are manual).
     * When the payment is undone, it gets the state the contract gives it now: cancelled if the contract
     * was cancelled or the stay ended before the period, shortened (days stayed) if the stay ended inside it.
     */
    private void applyContractState(RentInstallment i) {
        Contract c = i.getContract();
        if (c.getStatus() == ContractStatus.CANCELLED) {
            i.setStatus(InstallmentStatus.CANCELLED);
            return;
        }
        LocalDate stayEnd = stayEnd(c);
        if (i.getPeriodStart().isAfter(stayEnd)) {
            i.setStatus(InstallmentStatus.CANCELLED);
        } else if (i.getPeriodEnd().isAfter(stayEnd)) {
            i.setPeriodEnd(stayEnd);
            i.setAmount(partOfMonth(c.getMonthlyRent(), i.getPeriodStart(), stayEnd));
        }
    }

    /** Last day of the stay: after a room transfer it continues in the next contract (unless that was cancelled). */
    private LocalDate stayEnd(Contract c) {
        Contract last = c;
        while (true) {
            Contract next = null;
            for (Contract n : contractRepository.findByTransferredFromId(last.getId())) {
                if (n.getStatus() != ContractStatus.CANCELLED) next = n;
            }
            if (next == null) return last.getEndDate();
            last = next;
        }
    }

    // ---------- helpers ----------

    public static PaymentState stateOf(InstallmentStatus status, LocalDate dueDate, LocalDate today) {
        return switch (status) {
            case PAID -> PaymentState.PAID;
            case CANCELLED -> PaymentState.CANCELLED;
            case UNPAID -> dueDate.isBefore(today) ? PaymentState.OVERDUE : PaymentState.PENDING;
        };
    }

    /** Day rentDueDay of the month, but never before the period starts. */
    private LocalDate dueDate(LocalDate periodStart) {
        LocalDate d = periodStart.withDayOfMonth(Math.min(rentDueDay, periodStart.lengthOfMonth()));
        return d.isBefore(periodStart) ? periodStart : d;
    }

    private RentInstallment find(Long id) {
        return repository.findDetailed(id)
                .orElseThrow(() -> new NoSuchElementException("Installment not found: " + id));
    }

    private InstallmentResponse toResponse(RentInstallment i, LocalDate today, boolean staffView) {
        Room room = i.getContract().getRoom();
        return new InstallmentResponse(i.getId(), i.getContract().getId(),
                room.getBuilding().getName() + "-" + room.getRoomNumber(),
                i.getPeriodStart(), i.getPeriodEnd(), i.getDueDate(), i.getAmount(),
                stateOf(i.getStatus(), i.getDueDate(), today),
                i.getPaidAt(), i.getPaidBy(), i.getMethod(), i.getNote(),
                staffView ? i.getReceivedBy() : null);
    }
}