package com.dorm.informationsystem.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public class AnnouncementDtos {

    public record AnnouncementForm(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 4000) String body) {}

    public record AnnouncementItem(Long id, String title, String body, LocalDateTime createdAt,
                                   LocalDateTime updatedAt, String createdBy) {}

    public record StudentAnnouncement(Long id, String title, String body, LocalDateTime createdAt) {}
}
