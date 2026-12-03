package com.dorm.informationsystem.dto;

import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.List;

public class DormDtos {

    public record RoomResponse(Long id, String roomNumber, int floorNo, int capacity,
                               boolean active, String inactiveReason, Long roomTypeId, String roomTypeName) {}

    public record BuildingResponse(Long id, String name, int floorCount, List<RoomResponse> rooms) {}

    public record DormResponse(Long id, String name,
                               List<BuildingResponse> buildings) {}

    public record RoomStatusRequest(@NotEmpty List<Long> roomIds, boolean active, String reason, LocalDate date) {}

    public record RoomStatusResult(int changed, long affectedContracts){}
}