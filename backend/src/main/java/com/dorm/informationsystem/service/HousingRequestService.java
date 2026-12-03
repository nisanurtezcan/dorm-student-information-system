package com.dorm.informationsystem.service;

import com.dorm.informationsystem.dto.HousingDtos.*;
import com.dorm.informationsystem.dto.PageResult;
import com.dorm.informationsystem.entity.*;
import com.dorm.informationsystem.repository.ContractRepository;
import com.dorm.informationsystem.repository.HousingRequestRepository;
import com.dorm.informationsystem.repository.RoomTypeRepository;
import com.dorm.informationsystem.repository.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
public class HousingRequestService {

    private static final int MAX_ROOMMATES = 7;

    private final HousingRequestRepository repository;
    private final StudentRepository studentRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final ContractRepository contractRepository;

    @Transactional(readOnly = true)
    public PageResult<RequestItem> list(RequestStatus status, int page, int size) {
        int s = Math.min(Math.max(size, 1), 500);
        Pageable pageable = PageRequest.of(Math.max(page, 0), s,
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id")));
        Page<HousingRequest> result = status == null ? repository.findAll(pageable)
                : repository.findByStatus(status, pageable);
        List<RequestItem> items = new ArrayList<>();
        for (HousingRequest r : result.getContent()) items.add(toItem(r));
        return new PageResult<>(items, result.getTotalElements(), result.getNumber(), s);
    }

    @Transactional
    public RequestItem create(RequestForm f) {
        Student s = studentRepository.findById(f.studentId())
                .orElseThrow(() -> new NoSuchElementException("Student not found."));
        if (repository.existsByStudentIdAndStatus(s.getId(), RequestStatus.PENDING)) {
            throw new IllegalArgumentException("This student already has a pending request. Edit it instead.");
        }
        HousingRequest r = new HousingRequest();
        r.setStudent(s);
        apply(r, s, f);
        repository.save(r);
        return toItem(r);
    }

    /** The student's own requests (portal). */
    @Transactional(readOnly = true)
    public List<RequestItem> listMine(Long userId) {
        List<RequestItem> items = new ArrayList<>();
        for (HousingRequest r : repository.findByStudentIdOrderByCreatedAtDesc(studentByUser(userId).getId())) {
            items.add(toItem(r));
        }
        return items;
    }

    /** A request sent by the student: dates, room type and note. The manager can change the dates and adds roommates. */
    @Transactional
    public RequestItem createMine(Long userId, StudentRequestForm f) {
        Student s = studentByUser(userId);
        if (repository.existsByStudentIdAndStatus(s.getId(), RequestStatus.PENDING)) {
            throw new IllegalArgumentException("You already have a pending housing request.");
        }
        checkDates(s, f.startDate(), f.endDate());
        HousingRequest r = new HousingRequest();
        r.setStudent(s);
        r.setStartDate(f.startDate());
        r.setEndDate(f.endDate());
        r.setRoomType(f.roomTypeId() == null ? null : roomTypeRepository.findById(f.roomTypeId())
                .orElseThrow(() -> new IllegalArgumentException("Room type not found.")));
        r.setNote(f.note() == null || f.note().isBlank() ? null : f.note().trim());
        r.setCreatedByStudent(true);
        repository.save(r);
        return toItem(r);
    }

    @Transactional
    public RequestItem update(Long id, RequestForm f) {
        HousingRequest r = find(id);
        if (r.getStatus() != RequestStatus.PENDING) {
            throw new IllegalArgumentException("Only a pending request can be edited.");
        }
        apply(r, r.getStudent(), f);
        return toItem(r);
    }

    @Transactional
    public RequestItem cancel(Long id) {
        HousingRequest r = find(id);
        if (r.getStatus() != RequestStatus.PENDING) {
            throw new IllegalArgumentException("Only a pending request can be cancelled.");
        }
        r.setStatus(RequestStatus.CANCELLED);
        return toItem(r);
    }

    // ---------- validation ----------

    private void apply(HousingRequest r, Student s, RequestForm f) {
        if (s.getGender() == null) {
            throw new IllegalArgumentException("Set the student's gender first (Students > Edit).");
        }
        checkDates(s, f.startDate(), f.endDate());

        Integer level = f.occupancyLevel();
        if (level != null && (level < 1 || level > 8)) {
            throw new IllegalArgumentException("People per room must be between 1 and 8.");
        }
        RoomType type = f.roomTypeId() == null ? null : roomTypeRepository.findById(f.roomTypeId())
                .orElseThrow(() -> new IllegalArgumentException("Room type not found."));
        if (type != null && level != null && type.priceFor(level) == null) {
            throw new IllegalArgumentException("Room type \"" + type.getName() + "\" has no price for "
                    + level + " person(s).");
        }

        boolean alone = level != null && level == 1;
        Set<Student> roommates = new HashSet<>();

        if (alone) {
            if (f.roommateStudentIds() != null && !f.roommateStudentIds().isEmpty()) {
                throw new IllegalArgumentException("A student who wants to stay alone cannot pick roommates.");
            }
        } else if (f.roommateStudentIds() != null) {
            List<Long> ids = new ArrayList<>(new LinkedHashSet<>(f.roommateStudentIds())); // without duplicates
            if (ids.size() > MAX_ROOMMATES) throw new IllegalArgumentException("At most " + MAX_ROOMMATES + " roommates.");
            for (Long id : ids) {
                if (id.equals(s.getId())) throw new IllegalArgumentException("A student cannot pick themselves.");
                Student m = studentRepository.findById(id)
                        .orElseThrow(() -> new IllegalArgumentException("Selected roommate not found."));
                String name = m.getFirstName() + " " + m.getLastName();
                if (m.getGender() == null) throw new IllegalArgumentException(name + " has no gender set.");
                if (m.getGender() != s.getGender()) {
                    throw new IllegalArgumentException(name + " has a different gender. "
                            + "Automatic assignment only makes single-gender rooms; a mixed room is made by hand on the Contracts page.");
                }
                roommates.add(m);
            }
        }

        r.setStartDate(f.startDate());
        r.setEndDate(f.endDate());
        r.setRoomType(type);
        r.setOccupancyLevel(level);
        r.getRoommates().clear();
        r.getRoommates().addAll(roommates);
        // The note of a request sent by the student is the student's own message: the manager cannot change it
        if (!r.isCreatedByStudent()) r.setNote(f.note() == null || f.note().isBlank() ? null : f.note().trim());
    }

    private void checkDates(Student s, LocalDate start, LocalDate end) {
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("The end date must be after the start date.");
        }
        // same statuses as assignment confirm (ContractService.createFromRequest), so an accepted request can be placed
        if (contractRepository.studentHasOverlap(s.getId(), start, end, OccupancyRules.OCCUPYING)) {
            throw new IllegalArgumentException("The student already has a contract in these dates.");
        }
    }

    private Student studentByUser(Long userId) {
        return studentRepository.findByUserId(userId)
                .orElseThrow(() -> new NoSuchElementException("Student record not found."));
    }

    private HousingRequest find(Long id) {
        return repository.findDetailedById(id).orElseThrow(() -> new NoSuchElementException("Request not found."));
    }

    private RequestItem toItem(HousingRequest r) {
        Student s = r.getStudent();
        List<Student> mates = new ArrayList<>(r.getRoommates());
        mates.sort(Comparator.comparing(Student::getLastName).thenComparing(Student::getFirstName));
        List<Long> mateIds = new ArrayList<>();
        List<String> mateNames = new ArrayList<>();
        for (Student m : mates) {
            mateIds.add(m.getId());
            mateNames.add(m.getFirstName() + " " + m.getLastName());
        }
        return new RequestItem(r.getId(), s.getId(), s.getFirstName() + " " + s.getLastName(), s.getGender(),
                r.getStartDate(), r.getEndDate(),
                r.getRoomType() == null ? null : r.getRoomType().getId(),
                r.getRoomType() == null ? null : r.getRoomType().getName(),
                r.getOccupancyLevel(),
                mateIds,
                mateNames,
                r.getNote(), r.getStatus(), r.getContractId(), r.getCreatedAt(),
                r.isCreatedByStudent());
    }
}