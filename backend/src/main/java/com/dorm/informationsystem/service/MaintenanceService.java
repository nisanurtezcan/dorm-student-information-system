package com.dorm.informationsystem.service;

import com.dorm.informationsystem.dto.MaintenanceDtos.*;
import com.dorm.informationsystem.dto.PageResult;
import com.dorm.informationsystem.entity.*;
import com.dorm.informationsystem.repository.ContractRepository;
import com.dorm.informationsystem.repository.MaintenanceRequestRepository;
import com.dorm.informationsystem.repository.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * Maintenance reports: the student writes where the problem is and what it is. The student's room is added
 * automatically from the contract. The manager sets the status (processing / fixed) and a note.
 */
@Service
@RequiredArgsConstructor
public class MaintenanceService {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt", "id");

    private final MaintenanceRequestRepository repository;
    private final StudentRepository studentRepository;
    private final ContractRepository contractRepository;

    // ---------- student ----------

    @Transactional
    public MaintenanceItem create(Long userId, CreateRequest req) {
        Student s = studentByUser(userId);
        Room room = currentRoom(s);
        String location = blankToNull(req.location());
        if (room == null && location == null) {
            throw new IllegalArgumentException("No room is associated with your account. Write where the problem is.");
        }

        MaintenanceRequest m = new MaintenanceRequest();
        m.setStudent(s);
        m.setRoom(room);
        m.setLocation(location);
        m.setDescription(req.description().trim());
        repository.save(m);
        return toItem(m);
    }

    @Transactional(readOnly = true)
    public PageResult<MaintenanceItem> listForStudent(Long userId, int page, int size) {
        Student s = studentByUser(userId);
        return toPage(repository.findByStudentId(s.getId(), pageable(page, size)));
    }

    // ---------- manager ----------

    @Transactional(readOnly = true)
    public PageResult<MaintenanceItem> listForStaff(MaintenanceStatus status, int page, int size) {
        Pageable p = pageable(page, size);
        return toPage(status == null ? repository.findAll(p) : repository.findByStatus(status, p));
    }

    @Transactional(readOnly = true)
    public List<MaintenanceItem> listForStudentId(Long studentId) {
        List<MaintenanceItem> items = new ArrayList<>();
        for (MaintenanceRequest m : repository.findByStudentId(studentId, pageable(0, 50)).getContent()) {
            items.add(toItem(m));
        }
        return items;
    }

    @Transactional
    public MaintenanceItem setStatus(Long id, StatusRequest req) {
        MaintenanceRequest m = repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Report not found: " + id));
        LocalDateTime now = LocalDateTime.now();

        m.setStatus(req.status());
        m.setManagerNote(blankToNull(req.managerNote()));
        m.setUpdatedAt(now);
        if (req.status() == MaintenanceStatus.FIXED) {
            if (m.getFixedAt() == null) m.setFixedAt(now);
        } else {
            m.setFixedAt(null);
        }
        return toItem(m);
    }

    // ---------- helpers ----------

    /** The room of the stay that covers today, otherwise of the most recent stay (unsigned drafts are ignored). */
    private Room currentRoom(Student s) {
        List<Contract> stays = contractRepository.findStartedByStudent(s.getId(), LocalDate.now(), List.of(
                ContractStatus.ACTIVE, ContractStatus.TRANSFERRED, ContractStatus.TERMINATED, ContractStatus.COMPLETED));
        if (stays.isEmpty()) return null;
        return stays.get(0).getRoom();
    }

    private Pageable pageable(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50), NEWEST_FIRST);
    }

    private PageResult<MaintenanceItem> toPage(Page<MaintenanceRequest> result) {
        List<MaintenanceItem> items = new ArrayList<>();
        for (MaintenanceRequest m : result.getContent()) items.add(toItem(m));
        return new PageResult<>(items, result.getTotalElements(), result.getNumber(), result.getSize());
    }

    private MaintenanceItem toItem(MaintenanceRequest m) {
        Student st = m.getStudent();
        Room r = m.getRoom();
        String roomLabel = r == null ? null : r.getBuilding().getName() + "-" + r.getRoomNumber();
        return new MaintenanceItem(m.getId(), st.getId(), st.getFirstName() + " " + st.getLastName(),
                roomLabel, m.getLocation(), m.getDescription(), m.getStatus(), m.getManagerNote(),
                m.getCreatedAt(), m.getFixedAt());
    }

    private Student studentByUser(Long userId) {
        return studentRepository.findByUserId(userId)
                .orElseThrow(() -> new NoSuchElementException("Student record not found."));
    }

    private String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
