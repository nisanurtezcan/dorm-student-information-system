package com.dorm.informationsystem.service;

import com.dorm.informationsystem.entity.Contract;
import com.dorm.informationsystem.entity.ContractStatus;
import com.dorm.informationsystem.entity.Gender;

import java.time.LocalDate;
import java.util.*;

/** Room occupancy rules shared by manual contracts and automatic assignment. */
public final class OccupancyRules {

    private OccupancyRules() {}

    // Ended/terminated/transferred contracts have shortened end dates, so they stay correct for past dates
    public static final List<ContractStatus> OCCUPYING = List.of(
            ContractStatus.DRAFT, ContractStatus.ACTIVE, ContractStatus.TERMINATED,
            ContractStatus.TRANSFERRED, ContractStatus.COMPLETED);

    /** tier = the most people allowed in the room while this interval is active (its price tier). */
    public record Interval(LocalDate start, LocalDate end, int tier, Gender gender) {}

    public static Interval of(Contract c) {
        return new Interval(c.getStartDate(), c.getEndDate(), c.getOccupancyLevel(), c.getStudent().getGender());
    }

    private static boolean overlaps(Interval i, LocalDate from, LocalDate to) {
        return !i.start().isAfter(to) && !i.end().isBefore(from);
    }

    /** The headcount only changes when someone starts, so these are the only moments to check. */
    private static Set<LocalDate> checkPoints(List<Interval> list, LocalDate from, LocalDate to) {
        Set<LocalDate> points = new HashSet<>();
        points.add(from);
        for (Interval i : list) {
            if (!i.start().isBefore(from) && !i.start().isAfter(to)) points.add(i.start());
        }
        return points;
    }

    /**
     * Can one more person with this tier stay in [from, to]?
     * At every moment: headcount (including the new person) <= min(capacity, tier, tiers of everyone present).
     */
    public static boolean fits(Collection<Interval> all, int tier, LocalDate from, LocalDate to, int capacity) {
        List<Interval> list = overlapping(all, from, to);
        for (LocalDate p : checkPoints(list, from, to)) {
            int count = 1;
            int limit = Math.min(capacity, tier);
            for (Interval i : list) {
                if (!i.start().isAfter(p) && !i.end().isBefore(p)) {
                    count++;
                    limit = Math.min(limit, i.tier());
                }
            }
            if (count > limit) return false;
        }
        return true;
    }

    /** Most people present at the same time in [from, to] (for display and compactness). */
    public static int maxHeadcount(Collection<Interval> all, LocalDate from, LocalDate to) {
        List<Interval> list = overlapping(all, from, to);
        int max = 0;
        for (LocalDate p : checkPoints(list, from, to)) {
            int count = 0;
            for (Interval i : list) {
                if (!i.start().isAfter(p) && !i.end().isBefore(p)) count++;
            }
            max = Math.max(max, count);
        }
        return max;
    }

    public static boolean sameGender(Collection<Interval> all, Gender gender, LocalDate from, LocalDate to) {
        for (Interval i : all) {
            if (overlaps(i, from, to) && i.gender() != gender) return false;
        }
        return true;
    }

    /** The stays that overlap [from, to]. */
    private static List<Interval> overlapping(Collection<Interval> all, LocalDate from, LocalDate to) {
        List<Interval> result = new ArrayList<>();
        for (Interval i : all) {
            if (overlaps(i, from, to)) result.add(i);
        }
        return result;
    }
}