package com.dorm.informationsystem.dto;

import com.dorm.informationsystem.entity.Gender;
import com.dorm.informationsystem.entity.RequestStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class HousingDtos {

    public record RequestForm(
            @NotNull Long studentId,
            @NotNull LocalDate startDate,
            @NotNull LocalDate endDate,
            Long roomTypeId,
            Integer occupancyLevel,
            List<Long> roommateStudentIds,
            @Size(max = 500) String note) {}

    public record RequestItem(
            Long id, Long studentId, String studentName, Gender gender,
            LocalDate startDate, LocalDate endDate, Long roomTypeId, String roomTypeName,
            Integer occupancyLevel, List<Long> roommateIds, List<String> roommateNames,
            String note, RequestStatus status, Long contractId, LocalDateTime createdAt,
            boolean createdByStudent) {}

    /*Sent by the student from the portal: stay dates, a room type (null = any) and a note. */
    public record StudentRequestForm(
            @NotNull LocalDate startDate,
            @NotNull LocalDate endDate,
            Long roomTypeId,
            @Size(max = 500) String note) {}
}