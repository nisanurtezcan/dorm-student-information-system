package com.dorm.informationsystem.dto;

import com.dorm.informationsystem.entity.StudentStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class StatisticsDtos {

    public enum DebtFilter { ALL, ONE_MONTH, TWO_MONTHS, OVER_TWO_MONTHS }
    public record DebtorRow(Long studentId, String name, String studentNo, String phone, String email,
                            StudentStatus status, long monthsOverdue, BigDecimal totalDebt,
                            LocalDate oldestDueDate, long daysOverdue) {}

    public record DebtBucket(long students, BigDecimal amount) {}
    public record DebtSummary(DebtBucket total, DebtBucket oneMonth, DebtBucket twoMonths, DebtBucket overTwoMonths) {}
    public record DebtReport(DebtSummary summary, List<DebtorRow> debtors) {}

    /*genderNotSet = students whose gender has not been entered yet */
    public record GenderCount(long total, long female, long male, long genderNotSet) {}

    /*all = every registered student (all three statuses together) */
    public record StudentCounts(GenderCount all, GenderCount active, GenderCount prospect, GenderCount former) {}
}