package com.dorm.informationsystem.service;

import com.dorm.informationsystem.dto.RoomTypeDtos.*;
import com.dorm.informationsystem.entity.RoomType;
import com.dorm.informationsystem.entity.RoomTypePrice;
import com.dorm.informationsystem.repository.RoomRepository;
import com.dorm.informationsystem.repository.RoomTypeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class RoomTypeService {

    private final RoomTypeRepository repository;
    private final RoomRepository roomRepository;

    @Transactional(readOnly = true)
    public List<RoomTypeResponse> list() {
        // room type id -> number of rooms of that type
        Map<Long, Long> usage = new HashMap<>();
        for (Object[] row : roomRepository.countRoomsByType()) {
            usage.put((Long) row[0], (Long) row[1]);
        }
        List<RoomTypeResponse> result = new ArrayList<>();
        for (RoomType t : repository.findAll(Sort.by("capacity", "name"))) {
            result.add(toResponse(t, usage.getOrDefault(t.getId(), 0L)));
        }
        return result;
    }

    @Transactional
    public RoomTypeResponse create(RoomTypeRequest req) {
        String name = req.name().trim();
        if (repository.existsByNameIgnoreCase(name)) {
            throw new IllegalArgumentException("A room type with this name already exists: " + name);
        }
        RoomType t = new RoomType();
        t.setName(name);
        t.setCapacity(req.capacity());
        t.setDescription(blankToNull(req.description()));
        applyPrices(t, req.prices());
        repository.save(t);
        return toResponse(t, 0);
    }

    @Transactional
    public RoomTypeResponse update(Long id, RoomTypeRequest req) {
        RoomType t = find(id);
        String name = req.name().trim();
        if (repository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new IllegalArgumentException("A room type with this name already exists: " + name);
        }
        long used = roomRepository.countByRoomTypeId(id);
        if (used > 0 && req.capacity() != t.getCapacity()) {
            throw new IllegalArgumentException("This type is used by " + used
                    + " rooms, so the number of beds cannot change. Create a new type instead.");
        }
        t.setName(name);
        t.setCapacity(req.capacity());
        t.setDescription(blankToNull(req.description()));
        applyPrices(t, req.prices());
        return toResponse(t, used);
    }

    @Transactional
    public void delete(Long id) {
        RoomType t = find(id);
        long used = roomRepository.countByRoomTypeId(id);
        if (used > 0) {
            throw new IllegalArgumentException("This type is used by " + used + " rooms and cannot be deleted.");
        }
        repository.delete(t);
    }

    /** Updates tiers in place (avoids unique-key clashes between deletes and inserts). */
    private void applyPrices(RoomType t, List<PriceTier> tiers) {
        Map<Integer, PriceTier> wanted = new LinkedHashMap<>();
        for (PriceTier p : tiers) {
            if (p.occupants() > t.getCapacity()) {
                throw new IllegalArgumentException("A tier for " + p.occupants()
                        + " people is not possible in a " + t.getCapacity() + "-bed room.");
            }
            if (wanted.put(p.occupants(), p) != null) {
                throw new IllegalArgumentException("Tier for " + p.occupants() + " people is defined twice.");
            }
        }
        if (!wanted.containsKey(t.getCapacity())) {
            throw new IllegalArgumentException("A price for the full room (" + t.getCapacity() + " people) is required.");
        }

        // remove the tiers that are not wanted any more
        for (int i = t.getPrices().size() - 1; i >= 0; i--) {
            if (!wanted.containsKey(t.getPrices().get(i).getOccupants())) t.getPrices().remove(i);
        }
        // update the tiers that stay, then add the new ones
        for (RoomTypePrice p : t.getPrices()) {
            PriceTier w = wanted.remove(p.getOccupants());
            p.setMonthlyPrice(w.monthlyPrice());
            p.setDeposit(w.deposit());
        }
        for (PriceTier w : wanted.values()) {
            RoomTypePrice p = new RoomTypePrice();
            p.setRoomType(t);
            p.setOccupants(w.occupants());
            p.setMonthlyPrice(w.monthlyPrice());
            p.setDeposit(w.deposit());
            t.getPrices().add(p);
        }
    }

    private RoomType find(Long id) {
        return repository.findById(id).orElseThrow(() -> new NoSuchElementException("Room type not found."));
    }

    private String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private RoomTypeResponse toResponse(RoomType t, long roomCount) {
        List<PriceTier> prices = new ArrayList<>();
        for (RoomTypePrice p : t.getPrices()) {
            prices.add(new PriceTier(p.getOccupants(), p.getMonthlyPrice(), p.getDeposit()));
        }
        return new RoomTypeResponse(t.getId(), t.getName(), t.getCapacity(), t.getDescription(), prices, roomCount);
    }
}