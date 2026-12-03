package com.dorm.informationsystem.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public class InfoDtos {

    public record InfoForm(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 4000) String body) {}
    public record InfoItemResponse(Long id, String title, String body, LocalDateTime updatedAt) {}
}
