package com.dorm.informationsystem.service;

import com.dorm.informationsystem.dto.StatisticsDtos.*;
import com.dorm.informationsystem.entity.Gender;
import com.dorm.informationsystem.entity.InstallmentStatus;
import com.dorm.informationsystem.entity.StudentStatus;
import com.dorm.informationsystem.repository.RentInstallmentRepository;
import com.dorm.informationsystem.repository.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class StatisticsService {

    private final RentInstallmentRepository repository;
    private final StudentRepository studentRepository;

    /** The summary always covers every debtor; only the list is filtered. */
    @Transactional(readOnly = true)
    public DebtReport debt(DebtFilter filter) {
        LocalDate today = LocalDate.now();

        List<DebtorRow> all = new ArrayList<>();
        for (Object[] r : repository.overdueByStudent(InstallmentStatus.UNPAID, today)) {
            LocalDate oldestDue = (LocalDate) r[9];
            all.add(new DebtorRow((Long) r[0], r[1] + " " + r[2], (String) r[3], (String) r[4], (String) r[5],
                    (StudentStatus) r[6], ((Number) r[7]).longValue(), new BigDecimal(r[8].toString()),
                    oldestDue, ChronoUnit.DAYS.between(oldestDue, today)));
        }
        // most months overdue first, then the biggest debt
        all.sort(Comparator.comparingLong(DebtorRow::monthsOverdue).reversed()
                .thenComparing(DebtorRow::totalDebt, Comparator.reverseOrder()));

        DebtSummary summary = new DebtSummary(
                bucket(all, DebtFilter.ALL), bucket(all, DebtFilter.ONE_MONTH),
                bucket(all, DebtFilter.TWO_MONTHS), bucket(all, DebtFilter.OVER_TWO_MONTHS));

        return new DebtReport(summary, onlyMatching(all, filter));
    }

    /**
     * Number of students by stay status and gender, counted in the database.
     * Every registered student is included (PROSPECT, ACTIVE and FORMER).
     */
    @Transactional(readOnly = true)
    public StudentCounts students() {
        // [status][0 = female, 1 = male, 2 = gender not set]
        Map<StudentStatus, long[]> byStatus = new EnumMap<>(StudentStatus.class);
        for (StudentStatus st : StudentStatus.values()) byStatus.put(st, new long[3]);
        for (Object[] r : studentRepository.countByStatusAndGender()) {
            Gender g = (Gender) r[1];
            int col = g == Gender.FEMALE ? 0 : g == Gender.MALE ? 1 : 2;
            byStatus.get((StudentStatus) r[0])[col] += ((Number) r[2]).longValue();
        }
        long[] all = new long[3];
        for (long[] c : byStatus.values()) {
            for (int i = 0; i < 3; i++) all[i] += c[i];
        }
        return new StudentCounts(count(all), count(byStatus.get(StudentStatus.ACTIVE)),
                count(byStatus.get(StudentStatus.PROSPECT)), count(byStatus.get(StudentStatus.FORMER)));
    }

    private GenderCount count(long[] c) {
        return new GenderCount(c[0] + c[1] + c[2], c[0], c[1], c[2]);
    }

    private boolean matches(long months, DebtFilter filter) {
        return switch (filter) {
            case ALL -> months >= 1;
            case ONE_MONTH -> months == 1;
            case TWO_MONTHS -> months == 2;
            case OVER_TWO_MONTHS -> months > 2;
        };
    }

    private DebtBucket bucket(List<DebtorRow> rows, DebtFilter filter) {
        List<DebtorRow> list = onlyMatching(rows, filter);
        BigDecimal total = BigDecimal.ZERO;
        for (DebtorRow r : list) total = total.add(r.totalDebt());
        return new DebtBucket(list.size(), total);
    }

    private List<DebtorRow> onlyMatching(List<DebtorRow> rows, DebtFilter filter) {
        List<DebtorRow> result = new ArrayList<>();
        for (DebtorRow r : rows) {
            if (matches(r.monthsOverdue(), filter)) result.add(r);
        }
        return result;
    }
}