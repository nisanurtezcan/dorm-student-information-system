package com.dorm.informationsystem.service;

import com.dorm.informationsystem.dto.AssignmentDtos.*;
import com.dorm.informationsystem.entity.*;
import com.dorm.informationsystem.repository.ContractRepository;
import com.dorm.informationsystem.repository.HousingRequestRepository;
import com.dorm.informationsystem.repository.RoomRepository;
import com.dorm.informationsystem.service.AssignmentPlanner.*;
import com.dorm.informationsystem.service.OccupancyRules.Interval;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AssignmentService {

    private static final int MAX_REQUESTS = 500;

    private final HousingRequestRepository requestRepository;
    private final RoomRepository roomRepository;
    private final ContractRepository contractRepository;
    private final ContractService contractService;

    /** Builds a proposal. Nothing is saved. */
    @Transactional(readOnly = true)
    public PreviewResponse preview(PreviewRequest req) {
        List<Long> ids = new ArrayList<>(new LinkedHashSet<>(req.requestIds())); // without duplicates
        if (ids.size() > MAX_REQUESTS) {
            throw new IllegalArgumentException("At most " + MAX_REQUESTS + " requests at a time.");
        }

        // 1) the selected requests must all be pending and every student needs a gender
        List<HousingRequest> requests = requestRepository.findAllByIdIn(ids);
        if (requests.size() != ids.size()) throw new IllegalArgumentException("Some requests were not found.");
        for (HousingRequest r : requests) {
            if (r.getStatus() != RequestStatus.PENDING) {
                throw new IllegalArgumentException(name(r.getStudent()) + ": the request is no longer pending.");
            }
            if (r.getStudent().getGender() == null) {
                throw new IllegalArgumentException(name(r.getStudent()) + " has no gender set.");
            }
        }

        // 2) the rooms in scope (selected buildings and floors; nothing selected = the whole dorm)
        List<Room> rooms = new ArrayList<>();
        for (Room r : roomRepository.findAllWithBuilding()) {
            if (!r.isActive()) continue;
            if (req.buildingIds() != null && !req.buildingIds().isEmpty()
                    && !req.buildingIds().contains(r.getBuilding().getId())) continue;
            if (req.floorNos() != null && !req.floorNos().isEmpty()
                    && !req.floorNos().contains(r.getFloorNo())) continue;
            rooms.add(r);
        }

        // 3) the stays already in those rooms, between the earliest start and the latest end of the requests
        LocalDate min = requests.get(0).getStartDate();
        LocalDate max = requests.get(0).getEndDate();
        for (HousingRequest r : requests) {
            if (r.getStartDate().isBefore(min)) min = r.getStartDate();
            if (r.getEndDate().isAfter(max)) max = r.getEndDate();
        }
        Map<Long, List<Interval>> existing = new HashMap<>();
        for (Contract c : contractRepository.findOverlapping(min, max, OccupancyRules.OCCUPYING)) {
            Long roomId = c.getRoom().getId();
            if (!existing.containsKey(roomId)) existing.put(roomId, new ArrayList<>());
            existing.get(roomId).add(OccupancyRules.of(c));
        }

        List<RoomSlot> slots = new ArrayList<>();
        for (Room r : rooms) {
            Set<Integer> tiers = new HashSet<>();
            for (RoomTypePrice price : r.getRoomType().getPrices()) {
                tiers.add(price.getOccupants());
            }
            List<Interval> stays = new ArrayList<>(existing.getOrDefault(r.getId(), List.of()));
            slots.add(new RoomSlot(r.getId(), r.getCapacity(), r.getRoomType().getId(), tiers, stays));
        }

        // 4) a student who already has a contract in the requested dates (e.g. one made by hand) is not placed.
        //    Nothing is closed automatically: the manager cancels the request or changes its dates.
        List<UnplacedItem> unplaced = new ArrayList<>();
        List<Req> reqs = new ArrayList<>();
        for (HousingRequest r : requests) {
            Student s = r.getStudent();
            if (contractRepository.studentHasOverlap(s.getId(), r.getStartDate(), r.getEndDate(), OccupancyRules.OCCUPYING)) {
                unplaced.add(new UnplacedItem(r.getId(), name(s),
                        "Already has a contract in these dates. Cancel the request or change its dates."));
                continue;
            }
            Set<Long> friendIds = new HashSet<>();
            for (Student mate : r.getRoommates()) {
                friendIds.add(mate.getId());
            }
            Long roomTypeId = r.getRoomType() == null ? null : r.getRoomType().getId();
            reqs.add(new Req(r.getId(), s.getId(), name(s), s.getGender(), r.getStartDate(), r.getEndDate(),
                    roomTypeId, r.getOccupancyLevel(), friendIds));
        }

        // 5) run the algorithm
        Result result = AssignmentPlanner.plan(reqs, slots);

        // 6) turn the result into rows for the screen
        Map<Long, HousingRequest> requestById = new HashMap<>();
        for (HousingRequest r : requests) requestById.put(r.getId(), r);
        Map<Long, Room> roomById = new HashMap<>();
        for (Room r : rooms) roomById.put(r.getId(), r);

        List<PlacementItem> placements = new ArrayList<>();
        for (Placement p : result.placements()) {
            HousingRequest hr = requestById.get(p.requestId());
            Room room = roomById.get(p.roomId());
            int tier = hr.getOccupancyLevel() == null ? room.getCapacity() : hr.getOccupancyLevel();
            RoomTypePrice price = room.getRoomType().priceFor(tier); // the planner only picks rooms that offer the tier
            placements.add(new PlacementItem(hr.getId(), hr.getStudent().getId(), name(hr.getStudent()),
                    room.getId(), room.getBuilding().getName() + "-" + room.getRoomNumber(),
                    room.getBuilding().getName(), room.getFloorNo(), room.getRoomType().getName(), tier,
                    hr.getStartDate(), hr.getEndDate(), price.getMonthlyPrice(), price.getDeposit(), p.unitNo()));
        }
        placements.sort(Comparator.comparing(PlacementItem::roomLabel).thenComparing(PlacementItem::studentName));

        for (Unplaced u : result.unplaced()) {
            unplaced.add(new UnplacedItem(u.requestId(), name(requestById.get(u.requestId()).getStudent()), u.reason()));
        }
        return new PreviewResponse(placements, unplaced, result.warnings());
    }

    /** All or nothing: if one fails, no contract is created. Rules are re-validated on the server. */
    @Transactional
    public ConfirmResult confirm(ConfirmRequest req) {
        // Rooms are locked in id order, so two confirmations can never wait for each other (deadlock)
        List<AssignmentItem> items = new ArrayList<>(req.assignments());
        items.sort(Comparator.comparing(AssignmentItem::roomId));

        Set<Long> seen = new HashSet<>();
        int created = 0;
        for (AssignmentItem a : items) {
            if (!seen.add(a.requestId())) throw new IllegalArgumentException("The same request was sent twice.");
            HousingRequest hr = requestRepository.findDetailedById(a.requestId())
                    .orElseThrow(() -> new NoSuchElementException("Request not found: " + a.requestId()));
            Room room = roomRepository.findByIdForUpdate(a.roomId())
                    .orElseThrow(() -> new NoSuchElementException("Room not found: " + a.roomId()));
            try {
                contractService.createFromRequest(hr, room);
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException(name(hr.getStudent()) + ": " + e.getMessage()
                        + " No contract was created, generate the preview again.");
            }
            created++;
        }
        return new ConfirmResult(created);
    }

    private String name(Student s) {
        return s.getFirstName() + " " + s.getLastName();
    }
}