package com.dorm.informationsystem.dto;

import com.dorm.informationsystem.entity.MaintenanceStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public class MaintenanceDtos {

    //location: where the problem is (e.g. "kitchen, 3rd floor"); optional when the student has a room
    public record CreateRequest(
            @Size(max = 100) String location,
            @NotBlank @Size(max = 1000) String description) {}
    public record StatusRequest(
            @NotNull MaintenanceStatus status,
            @Size(max = 500) String managerNote) {}
    public record MaintenanceItem(
            Long id, Long studentId, String studentName, String roomLabel, String location,
            String description, MaintenanceStatus status, String managerNote,
            LocalDateTime createdAt, LocalDateTime fixedAt) {}
}
