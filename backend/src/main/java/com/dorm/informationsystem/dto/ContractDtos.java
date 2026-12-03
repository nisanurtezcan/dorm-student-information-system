package com.dorm.informationsystem.dto;

import com.dorm.informationsystem.entity.ContractStatus;
import com.dorm.informationsystem.entity.Gender;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class ContractDtos {

    //occupancyLevel null = standard (as many people as the room holds)
    public record ContractRequest(
            @NotNull Long studentId,
            @NotNull Long roomId,
            @NotNull LocalDate startDate,
            @NotNull LocalDate endDate,
            Integer occupancyLevel,
            @NotNull @DecimalMin("0") BigDecimal monthlyRent,
            @NotNull @DecimalMin("0") BigDecimal depositAmount,
            boolean allowMixedGender) {}

    public record RoommateInfo(Long studentId, String name, Gender gender,
                               LocalDate startDate, LocalDate endDate) {}
    public record ContractResponse(
            Long id, Long studentId, String studentName, Gender studentGender,
            Long roomId, String roomLabel, String buildingName, int floorNo, int capacity, boolean roomActive,
            String roomTypeName, int occupancyLevel,
            LocalDate startDate, LocalDate endDate,
            BigDecimal monthlyRent, BigDecimal depositAmount,
            ContractStatus status, LocalDate signedDate, LocalDate terminatedAt, Long transferredFromId,
            boolean mixedGender, List<RoommateInfo> roommates) {}
    public record DateRequest(LocalDate date) {}

    public record TransferRequest(@NotNull Long roomId, LocalDate date) {}

    public record AvailableRoom(Long roomId, String label, String buildingName, int floorNo, int capacity,
                                int freeBeds, String roomTypeName, int level,
                                BigDecimal monthlyPrice, BigDecimal deposit, boolean mixed) {}
    public record Occupant(Long contractId, Long roomId, Long studentId, String studentName,
        ContractStatus status, int level) {}
}