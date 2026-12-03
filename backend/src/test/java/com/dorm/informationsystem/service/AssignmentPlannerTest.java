package com.dorm.informationsystem.service;

import com.dorm.informationsystem.entity.Gender;
import com.dorm.informationsystem.service.AssignmentPlanner.*;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class AssignmentPlannerTest {

    private static final LocalDate S = LocalDate.of(2026, 9, 1);
    private static final LocalDate E = LocalDate.of(2027, 2, 1);

    private Req req(long id, Gender g, Integer level, Long... friends) {
        return new Req(id, id, "S" + id, g, S, E, null, level, Set.of(friends));
    }

    private Req dated(long id, Gender g, LocalDate s, LocalDate e, Long... friends) {
        return new Req(id, id, "S" + id, g, s, e, null, null, Set.of(friends));
    }

    private RoomSlot room(long id, int capacity) {
        Set<Integer> levels = IntStream.rangeClosed(1, capacity).boxed().collect(Collectors.toSet());
        return new RoomSlot(id, capacity, 1L, levels, new ArrayList<>());
    }

    private Map<Long, Long> roomOf(Result r) {
        return r.placements().stream().collect(Collectors.toMap(Placement::requestId, Placement::roomId));
    }

    @Test
    void friendsShareARoomAndRoomsFillUp() {
        Result r = AssignmentPlanner.plan(List.of(
                        req(1, Gender.FEMALE, null, 2L), req(2, Gender.FEMALE, null),
                        req(3, Gender.FEMALE, null), req(4, Gender.FEMALE, null)),
                List.of(room(10, 2), room(11, 2)));

        Map<Long, Long> roomOf = roomOf(r);
        assertEquals(4, roomOf.size());
        assertEquals(roomOf.get(1L), roomOf.get(2L));
        assertEquals(roomOf.get(3L), roomOf.get(4L));
    }

    @Test
    void oneSidedAndChainedWishesMakeOneGroup() {
        // A wants B, B named nobody, C wants A: all three share a room
        Result r = AssignmentPlanner.plan(List.of(
                        req(1, Gender.FEMALE, null, 2L), req(2, Gender.FEMALE, null), req(3, Gender.FEMALE, null, 1L)),
                List.of(room(10, 2), room(11, 3)));

        Map<Long, Long> roomOf = roomOf(r);
        assertEquals(Set.of(11L), new HashSet<>(roomOf.values()));
        assertEquals(3, r.placements().stream().map(Placement::unitNo).filter(n -> n == 1).count());
    }

    @Test
    void wishBetweenDifferentGendersIsIgnored() {
        Result r = AssignmentPlanner.plan(List.of(
                        req(1, Gender.FEMALE, null, 2L), req(2, Gender.MALE, null)),
                List.of(room(10, 2), room(11, 2)));

        Map<Long, Long> roomOf = roomOf(r);
        assertEquals(2, roomOf.size());
        assertNotEquals(roomOf.get(1L), roomOf.get(2L));
        assertTrue(r.warnings().stream().anyMatch(w -> w.contains("different genders")));
    }

    @Test
    void gendersNeverShareARoom() {
        Result r = AssignmentPlanner.plan(List.of(
                        req(1, Gender.FEMALE, null), req(2, Gender.MALE, null)),
                List.of(room(10, 2)));

        assertEquals(1, r.placements().size());
        assertEquals(1, r.unplaced().size());
    }

    @Test
    void aloneBlocksTheWholeRoom() {
        Result r = AssignmentPlanner.plan(List.of(
                        req(1, Gender.FEMALE, 1), req(2, Gender.FEMALE, null)),
                List.of(room(10, 2)));

        assertEquals(Set.of(1L), roomOf(r).keySet());
        assertEquals(1, r.unplaced().size());
    }

    @Test
    void twoPeopleTierBlocksTheThirdBed() {
        // Room of 3. Two students want the "2 people" tier, one wants the standard (3 people) tier.
        Result r = AssignmentPlanner.plan(List.of(
                        req(1, Gender.FEMALE, 2), req(2, Gender.FEMALE, 2), req(3, Gender.FEMALE, null)),
                List.of(room(10, 3)));

        assertEquals(Set.of(1L, 2L), roomOf(r).keySet());
        assertEquals(1, r.unplaced().size());
    }

    @Test
    void standardTierFillsEveryBed() {
        Result r = AssignmentPlanner.plan(List.of(
                        req(1, Gender.MALE, null), req(2, Gender.MALE, null), req(3, Gender.MALE, null)),
                List.of(room(10, 3)));

        assertEquals(3, r.placements().size());
    }

    @Test
    void bestFitPrefersTheRoomWithLeastSpaceLeft() {
        RoomSlot half = room(11, 3);
        half.intervals().add(new OccupancyRules.Interval(S, E, 3, Gender.MALE));
        Result r = AssignmentPlanner.plan(List.of(req(1, Gender.MALE, null, 2L), req(2, Gender.MALE, null)),
                List.of(room(10, 4), half));

        assertEquals(Set.of(11L), new HashSet<>(roomOf(r).values()));
    }

    @Test
    void sameInputGivesSameResult() {
        List<Req> reqs = List.of(
                req(1, Gender.MALE, null), req(2, Gender.MALE, null),
                req(3, Gender.MALE, null), req(4, Gender.MALE, null));

        Result a = AssignmentPlanner.plan(reqs, List.of(room(10, 2), room(11, 2), room(12, 2)));
        Result b = AssignmentPlanner.plan(reqs, List.of(room(10, 2), room(11, 2), room(12, 2)));
        assertEquals(roomOf(a), roomOf(b));
    }

    @Test
    void friendsWithDifferentButOverlappingDatesShareARoom() {
        Result r = AssignmentPlanner.plan(List.of(
                        dated(1, Gender.FEMALE, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 10, 1), 2L),
                        dated(2, Gender.FEMALE, LocalDate.of(2026, 9, 15), LocalDate.of(2026, 12, 1)),
                        dated(3, Gender.FEMALE, LocalDate.of(2026, 10, 15), LocalDate.of(2026, 12, 1))),
                List.of(room(10, 2)));

        assertEquals(3, r.placements().size());
        assertEquals(Set.of(10L), new HashSet<>(roomOf(r).values()));
    }

    @Test
    void friendsWithoutOverlappingDatesAreNotGrouped() {
        Result r = AssignmentPlanner.plan(List.of(
                        dated(1, Gender.FEMALE, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 10, 1), 2L),
                        dated(2, Gender.FEMALE, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 1))),
                List.of(room(10, 2)));

        assertFalse(r.warnings().isEmpty());
    }

    @Test
    void greedyDoesNotAlwaysFindTheBestResult() {
        // Known limitation of the greedy approach.
        // Rooms: 3 beds (empty), 2 beds (empty), 2 beds with one male student already living there.
        // Units: a female pair, a male pair, one male and one female student.
        // The female pair is older, so it goes first and takes the empty 2-bed room; the single female
        // student finds no room (5 of 6). Placing the male pair in the 2-bed room first would place everyone.
        RoomSlot withMale = room(12, 2);
        withMale.intervals().add(new OccupancyRules.Interval(S, E, 2, Gender.MALE));
        Result r = AssignmentPlanner.plan(List.of(
                        req(1, Gender.FEMALE, null, 2L), req(2, Gender.FEMALE, null),
                        req(3, Gender.MALE, null, 4L), req(4, Gender.MALE, null),
                        req(5, Gender.MALE, null), req(6, Gender.FEMALE, null)),
                List.of(room(10, 3), room(11, 2), withMale));

        assertEquals(5, r.placements().size());
        assertEquals(6L, (long) r.unplaced().get(0).requestId());
    }
}
