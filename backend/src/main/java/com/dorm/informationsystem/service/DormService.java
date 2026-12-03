package com.dorm.informationsystem.service;

import com.dorm.informationsystem.dto.DormDtos.*;
import com.dorm.informationsystem.entity.Building;
import com.dorm.informationsystem.entity.ContractStatus;
import com.dorm.informationsystem.entity.Dorm;
import com.dorm.informationsystem.entity.Room;
import com.dorm.informationsystem.repository.ContractRepository;
import com.dorm.informationsystem.repository.DormRepository;
import com.dorm.informationsystem.repository.RoomRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

/**
 * The dormitory structure (buildings, floors, rooms) is not edited in the application: the layout of the
 * Šiauliai Academy dormitory is loaded by a database migration (V23). Only room availability changes here.
 */
@Service
@RequiredArgsConstructor
public class DormService {

    private final DormRepository dormRepository;
    private final ContractRepository contractRepository;
    private final RoomRepository roomRepository;

    @Transactional(readOnly = true)
    public DormResponse get() {
        List<Dorm> dorms = dormRepository.findAll();
        if (dorms.isEmpty()) return null; // no dorm loaded yet
        return toResponse(dorms.get(0));
    }

    /** Takes rooms out of service or opens them again. Returns how many contracts are affected. */
    @Transactional
    public RoomStatusResult setRoomStatus(RoomStatusRequest req) {
        List<Room> rooms = roomRepository.findAllById(req.roomIds());
        if (rooms.isEmpty()) throw new NoSuchElementException("Room not found.");

        String reason = (req.reason() == null || req.reason().isBlank()) ? null : req.reason().trim();
        if (!req.active() && reason == null) {
            throw new IllegalArgumentException("Enter a reason for taking the rooms out of service.");
        }
        LocalDate since = req.date() != null ? req.date() : LocalDate.now();

        int changed = 0;
        for (Room r : rooms) {
            if (r.isActive() == req.active()) continue;
            r.setActive(req.active());
            r.setInactiveReason(req.active() ? null : reason);
            changed++;
        }
        long affected = 0;
        if (!req.active()) {
            List<Long> roomIds = new ArrayList<>();
            for (Room r : rooms) roomIds.add(r.getId());
            affected = contractRepository.countAffected(roomIds, List.of(ContractStatus.DRAFT, ContractStatus.ACTIVE), since);
        }
        return new RoomStatusResult(changed, affected);
    }

    private DormResponse toResponse(Dorm d) {
        List<BuildingResponse> buildings = new ArrayList<>();
        for (Building b : d.getBuildings()) {
            List<RoomResponse> rooms = new ArrayList<>();
            for (Room r : b.getRooms()) {
                rooms.add(new RoomResponse(r.getId(), r.getRoomNumber(), r.getFloorNo(), r.getCapacity(),
                        r.isActive(), r.getInactiveReason(), r.getRoomType().getId(), r.getRoomType().getName()));
            }
            buildings.add(new BuildingResponse(b.getId(), b.getName(), b.getFloorCount(), rooms));
        }
        return new DormResponse(d.getId(), d.getName(), buildings);
    }
}
