package com.dorm.informationsystem.service;

import com.dorm.informationsystem.dto.ContractDtos.*;
import com.dorm.informationsystem.entity.*;
import com.dorm.informationsystem.repository.ContractRepository;
import com.dorm.informationsystem.repository.HousingRequestRepository;
import com.dorm.informationsystem.repository.RoomRepository;
import com.dorm.informationsystem.repository.StudentRepository;
import com.dorm.informationsystem.service.OccupancyRules.Interval;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

import static com.dorm.informationsystem.service.OccupancyRules.OCCUPYING;

@Service
@RequiredArgsConstructor
public class ContractService {

    private static final List<ContractStatus> CURRENT = List.of(ContractStatus.DRAFT, ContractStatus.ACTIVE);

    private final ContractRepository contractRepository;
    private final StudentRepository studentRepository;
    private final RoomRepository roomRepository;
    private final HousingRequestRepository housingRequestRepository;
    private final InstallmentService installmentService;

    /** Student portal: no roommate details (MeService builds its own name list). */
    @Transactional(readOnly = true)
    public List<ContractResponse> list(Long studentId) {
        List<ContractResponse> result = new ArrayList<>();
        for (Contract c : load(studentId)) {
            result.add(toResponse(c, List.of()));
        }
        return result;
    }

    /** Manager: every current contract comes with its current roommates. */
    @Transactional(readOnly = true)
    public List<ContractResponse> listForStaff(Long studentId) {
        List<Contract> contracts = load(studentId);
        LocalDate today = LocalDate.now();

        // rooms of the current contracts
        Set<Long> roomIds = new HashSet<>();
        for (Contract c : contracts) {
            if (isCurrent(c, today)) roomIds.add(c.getRoom().getId());
        }

        // every current contract in those rooms, grouped by room (one query)
        Map<Long, List<Contract>> byRoom = new HashMap<>();
        if (!roomIds.isEmpty()) {
            for (Contract c : contractRepository.findByRoomIdsAndStatuses(roomIds, CURRENT)) {
                Long roomId = c.getRoom().getId();
                if (!byRoom.containsKey(roomId)) byRoom.put(roomId, new ArrayList<>());
                byRoom.get(roomId).add(c);
            }
        }

        List<ContractResponse> result = new ArrayList<>();
        for (Contract c : contracts) {
            result.add(toResponse(c, roommatesOf(c, byRoom, today)));
        }
        return result;
    }

    /** Rooms that can host this stay. level null = standard (the room's full capacity). */
    @Transactional(readOnly = true)
    public List<AvailableRoom> availableRooms(LocalDate from, LocalDate to, Gender gender,
                                              Integer level, boolean ignoreGender, Long excludeContractId) {
        validateRange(from, to);
        // stays in these dates, grouped by room
        Map<Long, List<Interval>> byRoom = new HashMap<>();
        for (Contract c : contractRepository.findOverlapping(from, to, OCCUPYING)) {
            if (c.getId().equals(excludeContractId)) continue; // the draft being edited
            Long roomId = c.getRoom().getId();
            if (!byRoom.containsKey(roomId)) byRoom.put(roomId, new ArrayList<>());
            byRoom.get(roomId).add(OccupancyRules.of(c));
        }

        List<AvailableRoom> result = new ArrayList<>();
        for (Room r : roomRepository.findAllWithBuilding()) {
            if (!r.isActive()) continue;
            int tier = level == null ? r.getCapacity() : level;
            if (tier < 1 || tier > r.getCapacity()) continue;
            RoomTypePrice price = r.getRoomType().priceFor(tier);
            if (price == null) continue;

            List<Interval> existing = byRoom.getOrDefault(r.getId(), List.of());
            boolean sameGender = OccupancyRules.sameGender(existing, gender, from, to);
            if (!sameGender && !ignoreGender) continue;
            if (!OccupancyRules.fits(existing, tier, from, to, r.getCapacity())) continue;

            result.add(new AvailableRoom(r.getId(), label(r), r.getBuilding().getName(), r.getFloorNo(),
                    r.getCapacity(), r.getCapacity() - OccupancyRules.maxHeadcount(existing, from, to),
                    r.getRoomType().getName(), tier, price.getMonthlyPrice(), price.getDeposit(), !sameGender));
        }
        return result;
    }

    @Transactional
    public ContractResponse create(ContractRequest req) {
        validateRange(req.startDate(), req.endDate());

        Student student = studentRepository.findById(req.studentId())
                .orElseThrow(() -> new NoSuchElementException("Student not found."));
        requireGender(student);
        if (contractRepository.studentHasOverlap(student.getId(), req.startDate(), req.endDate(), OCCUPYING)) {
            throw new IllegalArgumentException("This student already has a contract in the selected dates.");
        }

        Room room = roomRepository.findByIdForUpdate(req.roomId())
                .orElseThrow(() -> new NoSuchElementException("Room not found."));
        int level = req.occupancyLevel() == null ? room.getCapacity() : req.occupancyLevel();
        checkRoom(room, student.getGender(), level, req.startDate(), req.endDate(),
                req.allowMixedGender(), true, null);

        Contract c = new Contract();
        c.setStudent(student);
        c.setRoom(room);
        c.setStartDate(req.startDate());
        c.setEndDate(req.endDate());
        c.setOccupancyLevel(level);
        c.setMonthlyRent(req.monthlyRent());
        c.setDepositAmount(req.depositAmount());
        c.setMixedGender(req.allowMixedGender());
        c.setStatus(ContractStatus.DRAFT);
        contractRepository.save(c);

        return toResponse(c, List.of());
    }

    /**
     * Edits an unsigned (DRAFT) contract: dates, room, tier, rent, deposit and the mixed-gender flag.
     * The same checks as for a new contract apply; the draft itself is ignored in the overlap checks.
     * A draft has no installments yet (they are created on signing), so nothing else has to change.
     * A linked housing request stays ASSIGNED and keeps its original dates as history.
     */
    @Transactional
    public ContractResponse update(Long id, ContractRequest req) {
        Contract c = find(id);
        if (c.getStatus() != ContractStatus.DRAFT) {
            throw new IllegalArgumentException("Only an unsigned (DRAFT) contract can be edited.");
        }
        Student student = c.getStudent();
        if (!student.getId().equals(req.studentId())) {
            throw new IllegalArgumentException("The student of a contract cannot be changed. Cancel it and create a new one.");
        }
        validateRange(req.startDate(), req.endDate());
        requireGender(student);
        if (contractRepository.studentHasOverlapExcept(student.getId(), id, req.startDate(), req.endDate(), OCCUPYING)) {
            throw new IllegalArgumentException("This student already has another contract in the selected dates.");
        }
        Room room = roomRepository.findByIdForUpdate(req.roomId())
                .orElseThrow(() -> new NoSuchElementException("Room not found."));
        int level = req.occupancyLevel() == null ? room.getCapacity() : req.occupancyLevel();
        checkRoom(room, student.getGender(), level, req.startDate(), req.endDate(),
                req.allowMixedGender(), true, id);

        c.setRoom(room);
        c.setStartDate(req.startDate());
        c.setEndDate(req.endDate());
        c.setOccupancyLevel(level);
        c.setMonthlyRent(req.monthlyRent());
        c.setDepositAmount(req.depositAmount());
        c.setMixedGender(req.allowMixedGender());

        return toResponse(c, List.of());
    }

    private void requireGender(Student student) {
        if (student.getGender() == null) {
            throw new IllegalArgumentException("Set the student's gender first (Students > Edit).");
        }
    }

    /** Creates a DRAFT contract from a request (automatic assignment). Price and deposit come from the tier. */
    @Transactional
    public Contract createFromRequest(HousingRequest r, Room room) {
        if (r.getStatus() != RequestStatus.PENDING) {
            throw new IllegalArgumentException("The request is no longer pending.");
        }
        Student s = r.getStudent();
        if (s.getGender() == null) throw new IllegalArgumentException("The student has no gender set.");
        if (r.getRoomType() != null && !r.getRoomType().getId().equals(room.getRoomType().getId())) {
            throw new IllegalArgumentException("The room type does not match the request.");
        }
        if (contractRepository.studentHasOverlap(s.getId(), r.getStartDate(), r.getEndDate(), OCCUPYING)) {
            throw new IllegalArgumentException("The student already has a contract in these dates.");
        }
        int level = r.getOccupancyLevel() == null ? room.getCapacity() : r.getOccupancyLevel();
        checkRoom(room, s.getGender(), level, r.getStartDate(), r.getEndDate(), false, true, null);

        RoomTypePrice price = room.getRoomType().priceFor(level);
        Contract c = new Contract();
        c.setStudent(s);
        c.setRoom(room);
        c.setStartDate(r.getStartDate());
        c.setEndDate(r.getEndDate());
        c.setOccupancyLevel(level);
        c.setMonthlyRent(price.getMonthlyPrice());
        c.setDepositAmount(price.getDeposit());
        c.setMixedGender(false);
        c.setStatus(ContractStatus.DRAFT);
        contractRepository.save(c);

        r.setStatus(RequestStatus.ASSIGNED);
        r.setContractId(c.getId());
        return c;
    }

    @Transactional
    public ContractResponse sign(Long id, LocalDate signedDate) {
        Contract c = find(id);
        if (c.getStatus() != ContractStatus.DRAFT) {
            throw new IllegalArgumentException("Only an unsigned (DRAFT) contract can be signed.");
        }
        if (!c.getRoom().isActive()) {
            throw new IllegalArgumentException("The room is out of service. Change the room first.");
        }
        if (!c.isMixedGender() && hasGenderConflict(c)) {
            throw new IllegalArgumentException("There is a student of a different gender in this room during these dates. "
                    + "Edit the draft and choose another room, or allow a mixed-gender room.");
        }
        c.setSignedDate(signedDate != null ? signedDate : LocalDate.now());
        c.setStatus(ContractStatus.ACTIVE);
        c.getStudent().setStatus(StudentStatus.ACTIVE);
        installmentService.generate(c);

        // Signing after the start date is allowed (late paperwork); the installments follow the contract dates
        return toResponse(c, List.of());
    }

    /**
     * date = the student's last day (move-out day). The bed is free from the next day.
     * A room transfer splits one stay into a chain of contracts (older ones TRANSFERRED, the last one ACTIVE),
     * so the move-out day ends the whole stay:
     *  - on or before the first start date the stay never began: every contract of the chain becomes CANCELLED;
     *  - otherwise the contract that covers the date becomes TERMINATED and ends on it
     *    (on the move day of a transfer that is a one-day stay in the new room), and a move planned
     *    after the date never happens (that contract becomes CANCELLED).
     * Unpaid installments after the date are cancelled and the one containing the date is charged by days
     * stayed, on whichever contract of the chain it belongs to. Paid installments are kept (refunds are manual).
     */
    @Transactional
    public ContractResponse terminate(Long id, LocalDate date) {
        Contract c = find(id);
        if (c.getStatus() != ContractStatus.ACTIVE) {
            throw new IllegalArgumentException("Only an active contract can be terminated.");
        }
        LocalDate d = date != null ? date : LocalDate.now();
        if (d.isAfter(c.getEndDate())) {
            throw new IllegalArgumentException("The move-out date cannot be after the end date ("
                    + c.getEndDate() + "). The contract ends on its own on that day.");
        }

        List<Contract> chain = transferChain(c);
        boolean neverMovedIn = !d.isAfter(chain.get(0).getStartDate());
        for (Contract k : chain) {
            if (neverMovedIn || k.getStartDate().isAfter(d)) {
                k.setStatus(ContractStatus.CANCELLED);
                installmentService.cancelAllUnpaid(k);
            } else if (!k.getEndDate().isBefore(d)) {
                // the contract that covers the move-out day
                k.setEndDate(d);
                k.setTerminatedAt(d);
                k.setStatus(ContractStatus.TERMINATED);
                installmentService.cancelUnpaidAfter(k, d);
            } else {
                // an earlier room of the stay: its last installment (the month of the move) may contain the date
                installmentService.cancelUnpaidAfter(k, d);
            }
        }

        // the student stays ACTIVE until the move-out day has passed (ContractLifecycleService)
        LocalDate today = LocalDate.now();
        Student s = c.getStudent();
        if (neverMovedIn || d.isBefore(today)) {
            if (!contractRepository.existsByStudentIdAndStatusInAndEndDateGreaterThanEqual(s.getId(), CURRENT, today)) {
                // FORMER = has lived in the dorm; a student whose only stay was cancelled before moving in is a PROSPECT again
                s.setStatus(livedInDorm(s.getId(), today) ? StudentStatus.FORMER : StudentStatus.PROSPECT);
            }
        }
        return toResponse(c, List.of());
    }

    /** The contracts of one stay that room transfers split up, oldest first (just [c] without transfers). */
    private List<Contract> transferChain(Contract c) {
        LinkedList<Contract> chain = new LinkedList<>();
        Contract k = c;
        chain.addFirst(k);
        while (k.getTransferredFromId() != null) {
            k = find(k.getTransferredFromId());
            chain.addFirst(k);
        }
        return chain;
    }

    /** True if the student has a stay that has really started (signed and start date reached). */
    private boolean livedInDorm(Long studentId, LocalDate today) {
        return !contractRepository.findStartedByStudent(studentId, today, List.of(ContractStatus.ACTIVE,
                ContractStatus.TERMINATED, ContractStatus.TRANSFERRED, ContractStatus.COMPLETED)).isEmpty();
    }

    @Transactional
    public ContractResponse cancel(Long id) {
        Contract c = find(id);
        if (c.getStatus() != ContractStatus.DRAFT) {
            throw new IllegalArgumentException("Only an unsigned (DRAFT) contract can be cancelled.");
        }
        c.setStatus(ContractStatus.CANCELLED);
        reopenRequest(c);
        return toResponse(c, List.of());
    }

    /** Room change. DRAFT: only the room changes. ACTIVE: the old contract is shortened and a new one opens (history kept). */
    @Transactional
    public ContractResponse transfer(Long id, Long roomId, LocalDate date) {
        Contract old = find(id);
        Room newRoom = roomRepository.findByIdForUpdate(roomId)
                .orElseThrow(() -> new NoSuchElementException("Room not found."));
        if (newRoom.getId().equals(old.getRoom().getId())) {
            throw new IllegalArgumentException("The student is already in this room.");
        }
        Gender gender = old.getStudent().getGender();
        int level = old.getOccupancyLevel();
        boolean allowMixed = old.isMixedGender();

        if (old.getStatus() != ContractStatus.DRAFT && old.getStatus() != ContractStatus.ACTIVE) {
            throw new IllegalArgumentException("Only a draft or active contract can change rooms.");
        }
        if (old.getStatus() == ContractStatus.ACTIVE
                && (date == null || date.isBefore(old.getStartDate()) || date.isAfter(old.getEndDate()))) {
            throw new IllegalArgumentException("The move date must be between the start and the end of the contract.");
        }
        // Draft, or a signed contract moved on its start day (not moved in yet): only the room changes
        if (old.getStatus() == ContractStatus.DRAFT || date.equals(old.getStartDate())) {
            checkRoom(newRoom, gender, level, old.getStartDate(), old.getEndDate(), allowMixed, false, null);
            old.setRoom(newRoom);
            return toResponse(old, List.of());
        }
        checkRoom(newRoom, gender, level, date, old.getEndDate(), allowMixed, false, null);

        Contract next = new Contract();
        next.setStudent(old.getStudent());
        next.setRoom(newRoom);
        next.setStartDate(date);
        next.setEndDate(old.getEndDate());
        next.setOccupancyLevel(level);
        next.setMonthlyRent(old.getMonthlyRent());      // price is a snapshot, it does not change on a move
        next.setDepositAmount(old.getDepositAmount());
        next.setMixedGender(allowMixed);
        next.setStatus(ContractStatus.ACTIVE);
        next.setSignedDate(old.getSignedDate());
        next.setTransferredFromId(old.getId());

        old.setEndDate(date.minusDays(1));
        old.setStatus(ContractStatus.TRANSFERRED);

        contractRepository.save(next);
        installmentService.moveFrom(old, next, date);
        return toResponse(next, List.of());
    }

    /** Who occupies rooms on a given day (Building View). */
    @Transactional(readOnly = true)
    public List<Occupant> occupancy(LocalDate date) {
        List<Occupant> result = new ArrayList<>();
        for (Contract c : contractRepository.findOverlapping(date, date, OCCUPYING)) {
            String name = c.getStudent().getFirstName() + " " + c.getStudent().getLastName();
            result.add(new Occupant(c.getId(), c.getRoom().getId(), c.getStudent().getId(), name,
                    c.getStatus(), c.getOccupancyLevel()));
        }
        return result;
    }

    /**
     * A draft created by automatic assignment goes back to the queue when it is cancelled:
     * its ASSIGNED request becomes PENDING again and can be assigned once more.
     * Only called for DRAFT contracts, so ACTIVE / TERMINATED transitions are never affected.
     */
    private void reopenRequest(Contract c) {
        Long studentId = c.getStudent().getId();
        for (HousingRequest r : housingRequestRepository.findByContractIdAndStatus(c.getId(), RequestStatus.ASSIGNED)) {
            if (!r.getStudent().getId().equals(studentId)) continue; // must be this student's own request
            // A student may have only one PENDING request (uq_request_pending_student). If a newer one
            // already exists, the old request is closed instead and keeps its link for traceability.
            if (housingRequestRepository.existsByStudentIdAndStatus(studentId, RequestStatus.PENDING)) {
                r.setStatus(RequestStatus.CANCELLED);
            } else {
                r.setStatus(RequestStatus.PENDING);
                r.setContractId(null);
            }
        }
    }

    // ---------- gender conflicts ----------

    /**
     * Current or future contracts of this student (not marked mixed gender) whose room has a student of the
     * other gender at the same time, e.g. after a gender correction. Returns room labels for a warning.
     * Nothing is changed automatically: the manager edits the draft or moves the student.
     */
    @Transactional(readOnly = true)
    public List<String> genderConflicts(Long studentId) {
        LocalDate today = LocalDate.now();
        List<String> rooms = new ArrayList<>();
        for (Contract c : contractRepository.findByStudentDetailed(studentId)) {
            if (isCurrent(c, today) && !c.isMixedGender() && hasGenderConflict(c)) {
                rooms.add(label(c.getRoom()) + " (" + c.getStatus() + " contract)");
            }
        }
        return rooms;
    }

    /** Someone of another gender shares the room with this contract (from today on). */
    private boolean hasGenderConflict(Contract c) {
        Gender gender = c.getStudent().getGender();
        LocalDate today = LocalDate.now();
        LocalDate from = c.getStartDate().isAfter(today) ? c.getStartDate() : today;
        if (from.isAfter(c.getEndDate())) return false;
        for (Contract other : contractRepository.findOverlappingInRoom(c.getRoom().getId(), from, c.getEndDate(), OCCUPYING)) {
            boolean sameStudent = other.getStudent().getId().equals(c.getStudent().getId());
            if (!sameStudent && other.getStudent().getGender() != gender) return true;
        }
        return false;
    }

    // ---------- rules ----------

    private boolean checkRoom(Room room, Gender gender, int level, LocalDate from, LocalDate to,
                              boolean allowMixed, boolean requirePrice, Long ignoreContractId) {
        if (!room.isActive()) {
            throw new IllegalArgumentException("This room is out of service"
                    + (room.getInactiveReason() != null ? " (" + room.getInactiveReason() + ")." : "."));
        }
        if (level < 1 || level > room.getCapacity()) {
            throw new IllegalArgumentException("This room holds " + room.getCapacity()
                    + " people, so a contract for " + level + " per room is not possible here.");
        }
        if (requirePrice && room.getRoomType().priceFor(level) == null) {
            throw new IllegalArgumentException("Room type \"" + room.getRoomType().getName()
                    + "\" has no price for " + level + " person(s). Add it on the Room Types page.");
        }
        List<Interval> existing = new ArrayList<>();
        for (Contract c : contractRepository.findOverlappingInRoom(room.getId(), from, to, OCCUPYING)) {
            if (!c.getId().equals(ignoreContractId)) existing.add(OccupancyRules.of(c));
        }

        boolean sameGender = OccupancyRules.sameGender(existing, gender, from, to);
        if (!sameGender && !allowMixed) {
            throw new IllegalArgumentException("There is a student of a different gender in this room during these dates.");
        }
        if (!OccupancyRules.fits(existing, level, from, to, room.getCapacity())) {
            throw new IllegalArgumentException(level == 1
                    ? "For sole use the room must be completely empty during these dates."
                    : "The room is full, or an existing contract limits it to fewer people, during these dates.");
        }
        return !sameGender;
    }

    private void validateRange(LocalDate from, LocalDate to) {
        if (from == null || to == null) throw new IllegalArgumentException("Start and end dates are required.");
        if (!to.isAfter(from)) throw new IllegalArgumentException("The end date must be after the start date.");
    }

    // ---------- helpers ----------

    private List<Contract> load(Long studentId) {
        return studentId == null ? contractRepository.findAllDetailed()
                : contractRepository.findByStudentDetailed(studentId);
    }

    private boolean isCurrent(Contract c, LocalDate today) {
        return CURRENT.contains(c.getStatus()) && !c.getEndDate().isBefore(today);
    }

    /** Other students in the same room whose dates overlap this contract and who have not left yet. */
    private List<RoommateInfo> roommatesOf(Contract c, Map<Long, List<Contract>> byRoom, LocalDate today) {
        List<RoommateInfo> roommates = new ArrayList<>();
        if (!isCurrent(c, today)) return roommates;

        for (Contract o : byRoom.getOrDefault(c.getRoom().getId(), List.of())) {
            if (o.getId().equals(c.getId())) continue;                               // the contract itself
            if (o.getStudent().getId().equals(c.getStudent().getId())) continue;     // the same student
            if (o.getEndDate().isBefore(today)) continue;                            // already left
            boolean overlaps = !o.getStartDate().isAfter(c.getEndDate()) && !o.getEndDate().isBefore(c.getStartDate());
            if (!overlaps) continue;

            Student s = o.getStudent();
            roommates.add(new RoommateInfo(s.getId(), s.getFirstName() + " " + s.getLastName(),
                    s.getGender(), o.getStartDate(), o.getEndDate()));
        }
        roommates.sort(Comparator.comparing(RoommateInfo::name));
        return roommates;
    }

    private Contract find(Long id) {
        return contractRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Contract not found: " + id));
    }

    private String label(Room r) {
        return r.getBuilding().getName() + "-" + r.getRoomNumber();
    }

    private ContractResponse toResponse(Contract c, List<RoommateInfo> roommates) {
        Student s = c.getStudent();
        Room r = c.getRoom();
        return new ContractResponse(c.getId(), s.getId(), s.getFirstName() + " " + s.getLastName(), s.getGender(),
                r.getId(), label(r), r.getBuilding().getName(), r.getFloorNo(), r.getCapacity(), r.isActive(),
                r.getRoomType().getName(), c.getOccupancyLevel(),
                c.getStartDate(), c.getEndDate(), c.getMonthlyRent(), c.getDepositAmount(),
                c.getStatus(), c.getSignedDate(), c.getTerminatedAt(), c.getTransferredFromId(),
                c.isMixedGender(), roommates);
    }
}