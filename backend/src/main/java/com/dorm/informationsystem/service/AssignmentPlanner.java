package com.dorm.informationsystem.service;

import com.dorm.informationsystem.entity.Gender;
import com.dorm.informationsystem.service.OccupancyRules.Interval;

import java.time.LocalDate;
import java.util.*;

/**
 * Automatic room assignment. Does not touch the database: takes input, returns a proposal (unit-testable).
 *
 * <p>Greedy and deterministic: roommate wishes form groups (union-find), the groups are sorted hardest
 * first (then first come, first served) and each group goes to the room that leaves the least free space.
 * A decision is never revisited. Groups are always single-gender; mixed rooms are only made by hand.</p>
 */
public final class AssignmentPlanner {

    private AssignmentPlanner() {}

    /** level null = standard (the room's full capacity); 1 = alone. */
    public record Req(Long requestId, Long studentId, String name, Gender gender, LocalDate start, LocalDate end,
                      Long roomTypeId, Integer level, Set<Long> friendStudentIds) {
        boolean alone() { return level != null && level == 1; }
    }

    /** levels = price tiers the room type offers. intervals is mutable: placed groups are added to it. */
    public record RoomSlot(Long roomId, int capacity, Long roomTypeId, Set<Integer> levels, List<Interval> intervals) {}

    public record Placement(Long requestId, Long roomId, int unitNo) {}

    public record Unplaced(Long requestId, String reason) {}

    public record Result(List<Placement> placements, List<Unplaced> unplaced, List<String> warnings) {}

    private record Unit(List<Req> members, Long typeId) {
        boolean alone() { return members.get(0).alone(); }
        boolean hasLevel() {
            for (Req m : members) {
                if (m.level() != null) return true;
            }
            return false;
        }
        long firstRequestId() {
            long first = Long.MAX_VALUE;
            for (Req m : members) first = Math.min(first, m.requestId());
            return first;
        }
    }

    private record Candidate(RoomSlot room, List<Interval> trial, int leftover) {}

    /** rooms must come in a fixed order (building, floor, number): equal candidates keep that order. */
    public static Result plan(List<Req> reqs, List<RoomSlot> rooms) {
        List<String> warnings = new ArrayList<>();
        List<Unit> units = new ArrayList<>(buildUnits(reqs, warnings));

        // Hardest first: alone > bigger group > typed > explicit tier; then the oldest request
        units.sort(Comparator.comparing((Unit u) -> !u.alone())
                .thenComparingInt(u -> -u.members().size())
                .thenComparing(u -> u.typeId() == null)
                .thenComparing(u -> !u.hasLevel())
                .thenComparingLong(Unit::firstRequestId));

        List<Placement> placements = new ArrayList<>();
        List<Unplaced> unplaced = new ArrayList<>();
        int unitNo = 0;

        for (Unit u : units) {
            unitNo++;
            boolean typeInScope = false;
            List<Candidate> candidates = new ArrayList<>();

            // the group's whole period: earliest start to latest end
            LocalDate from = u.members().get(0).start();
            LocalDate to = u.members().get(0).end();
            for (Req m : u.members()) {
                if (m.start().isBefore(from)) from = m.start();
                if (m.end().isAfter(to)) to = m.end();
            }

            for (RoomSlot r : rooms) {
                if (u.typeId() != null && !u.typeId().equals(r.roomTypeId())) continue;
                typeInScope = true;
                List<Interval> trial = tryPlace(u, r);
                if (trial == null) continue;
                candidates.add(new Candidate(r, trial, r.capacity() - OccupancyRules.maxHeadcount(trial, from, to)));
            }

            if (candidates.isEmpty()) {
                String reason = (u.typeId() != null && !typeInScope)
                        ? "The requested room type does not exist in the selected scope."
                        : "No suitable room left in scope (gender, dates, room type, tier or capacity).";
                if (u.members().size() > 1) reason += " (group of " + u.members().size() + ")";
                for (Req m : u.members()) unplaced.add(new Unplaced(m.requestId(), reason));
                continue;
            }

            // Best fit: the room with the least space left over (stable sort, so ties keep the room order)
            candidates.sort(Comparator.comparingInt(Candidate::leftover));
            Candidate chosen = candidates.get(0);
            chosen.room().intervals().clear();
            chosen.room().intervals().addAll(chosen.trial());
            for (Req m : u.members()) placements.add(new Placement(m.requestId(), chosen.room().roomId(), unitNo));
        }
        return new Result(placements, unplaced, warnings);
    }

    /** The tier a request gets in a room, or null if the room cannot offer it. */
    private static Integer tierFor(Req r, RoomSlot room) {
        int tier = r.level() == null ? room.capacity() : r.level();
        if (tier < 1 || tier > room.capacity() || !room.levels().contains(tier)) return null;
        return tier;
    }

    /** Adds the group member by member; every addition is checked for tier, gender and capacity. Null if it does not fit. */
    private static List<Interval> tryPlace(Unit u, RoomSlot r) {
        List<Interval> trial = new ArrayList<>(r.intervals());
        for (Req m : u.members()) {
            Integer tier = tierFor(m, r);
            if (tier == null) return null;
            if (!OccupancyRules.sameGender(trial, m.gender(), m.start(), m.end())) return null;
            if (!OccupancyRules.fits(trial, tier, m.start(), m.end(), r.capacity())) return null;
            trial.add(new Interval(m.start(), m.end(), tier, m.gender()));
        }
        return trial;
    }

    // ---------- grouping ----------

    private static boolean datesOverlap(Req a, Req b) {
        return !a.start().isAfter(b.end()) && !a.end().isBefore(b.start());
    }

    /** Roommate wishes are edges; the groups are the connected components (union-find). */
    private static List<Unit> buildUnits(List<Req> reqs, List<String> warnings) {
        int n = reqs.size();
        Map<Long, Integer> indexByStudent = new HashMap<>();
        for (int i = 0; i < n; i++) indexByStudent.put(reqs.get(i).studentId(), i);

        int[] parent = new int[n];
        for (int i = 0; i < n; i++) parent[i] = i; // at first everyone is their own group
        for (int i = 0; i < n; i++) {
            Req r = reqs.get(i);
            if (r.alone()) continue;
            for (Long friendId : r.friendStudentIds()) {
                Integer j = indexByStudent.get(friendId);
                if (j == null) {
                    warnings.add(r.name() + ": the requested roommate is not among the selected requests, preference ignored.");
                    continue;
                }
                Req o = reqs.get(j);
                if (o.alone()) {
                    warnings.add(r.name() + ": " + o.name() + " wants to stay alone, preference ignored.");
                } else if (!datesOverlap(r, o)) {
                    warnings.add(r.name() + " and " + o.name() + " have no overlapping dates, preference ignored.");
                } else if (r.gender() != o.gender()) {
                    warnings.add(r.name() + " and " + o.name() + " have different genders, preference ignored.");
                } else {
                    union(parent, i, j);
                }
            }
        }

        Map<Integer, List<Req>> components = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            components.computeIfAbsent(find(parent, i), k -> new ArrayList<>()).add(reqs.get(i));
        }

        List<Unit> units = new ArrayList<>();
        for (List<Req> component : components.values()) {
            List<String> nameList = new ArrayList<>();
            Set<Long> types = new HashSet<>();
            for (Req m : component) {
                nameList.add(m.name());
                if (m.roomTypeId() != null) types.add(m.roomTypeId());
            }
            String names = String.join(", ", nameList);
            Long typeId = null;
            if (types.size() == 1) {
                typeId = types.iterator().next();
            } else if (types.size() > 1) {
                warnings.add("Group (" + names + ") asks for different room types, room type preference ignored.");
            }
            units.add(new Unit(component, typeId));
        }
        return units;
    }

    private static int find(int[] parent, int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];
            x = parent[x];
        }
        return x;
    }

    private static void union(int[] parent, int a, int b) {
        parent[find(parent, a)] = find(parent, b);
    }
}
