package com.dorm.informationsystem.service;

import com.dorm.informationsystem.entity.Contract;
import com.dorm.informationsystem.entity.ContractStatus;
import com.dorm.informationsystem.entity.Student;
import com.dorm.informationsystem.entity.StudentStatus;
import com.dorm.informationsystem.repository.ContractRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ContractLifecycleService {

    private final ContractRepository contractRepository;

    /** Runs every day at 00:10 and when the application starts (catches up if the computer was off). */
    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(cron = "0 10 0 * * *")
    @Transactional
    public void completeExpiredContracts() {
        LocalDate today = LocalDate.now();
        List<Contract> expired = contractRepository.findByStatusAndEndDateBefore(ContractStatus.ACTIVE, today);

        for (Contract c : expired) {
            c.setStatus(ContractStatus.COMPLETED);
            Student s = c.getStudent();
            boolean hasOther = contractRepository.existsByStudentIdAndStatusInAndEndDateGreaterThanEqual(
                    s.getId(), List.of(ContractStatus.DRAFT, ContractStatus.ACTIVE), today);
            if (!hasOther) s.setStatus(StudentStatus.FORMER);
        }
        if (!expired.isEmpty()) log.info("{} contract(s) completed.", expired.size());

        // A contract terminated with a future move-out date: the student becomes FORMER once that day has passed
        for (Contract c : contractRepository.findByStatusAndEndDateBefore(ContractStatus.TERMINATED, today)) {
            Student s = c.getStudent();
            if (s.getStatus() != StudentStatus.ACTIVE) continue;
            boolean hasOther = contractRepository.existsByStudentIdAndStatusInAndEndDateGreaterThanEqual(
                    s.getId(), List.of(ContractStatus.DRAFT, ContractStatus.ACTIVE), today);
            if (!hasOther) s.setStatus(StudentStatus.FORMER);
        }
    }
}