package com.dorm.informationsystem.service;

import com.dorm.informationsystem.dto.ContractDtos.ContractResponse;
import com.dorm.informationsystem.dto.InstallmentDtos.InstallmentResponse;
import com.dorm.informationsystem.dto.MeDtos.MyContract;
import com.dorm.informationsystem.dto.StudentDtos.StudentResponse;
import com.dorm.informationsystem.entity.Contract;
import com.dorm.informationsystem.entity.ContractStatus;
import com.dorm.informationsystem.entity.Student;
import com.dorm.informationsystem.repository.ContractRepository;
import com.dorm.informationsystem.repository.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

@Service
@RequiredArgsConstructor
public class MeService {

    private static final List<ContractStatus> CURRENT = List.of(ContractStatus.DRAFT, ContractStatus.ACTIVE);

    private final StudentRepository studentRepository;
    private final StudentService studentService;
    private final ContractService contractService;
    private final ContractRepository contractRepository;
    private final InstallmentService installmentService;

    public StudentResponse profile(Long userId) {
        return studentService.get(student(userId).getId());
    }

    @Transactional(readOnly = true)
    public List<MyContract> contracts(Long userId) {
        Student s = student(userId);
        List<MyContract> result = new ArrayList<>();
        for (ContractResponse c : contractService.list(s.getId())) {
            result.add(new MyContract(c, roommates(s.getId(), c)));
        }
        return result;
    }

    public List<InstallmentResponse> installments(Long userId) {
        return installmentService.listForStudent(student(userId).getId(), false);
    }

    /** Only the names of the other students in the same room at the same time. */
    private List<String> roommates(Long studentId, ContractResponse c) {
        List<String> names = new ArrayList<>();
        if (!CURRENT.contains(c.status())) return names;
        for (Contract o : contractRepository.findOverlapping(c.startDate(), c.endDate(), CURRENT)) {
            if (!o.getRoom().getId().equals(c.roomId())) continue;
            if (o.getStudent().getId().equals(studentId)) continue;
            String name = o.getStudent().getFirstName() + " " + o.getStudent().getLastName();
            if (!names.contains(name)) names.add(name);
        }
        return names;
    }

    private Student student(Long userId) {
        return studentRepository.findByUserId(userId)
                .orElseThrow(() -> new NoSuchElementException("Student record not found."));
    }
}