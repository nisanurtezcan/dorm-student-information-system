package com.dorm.informationsystem.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public class BeddingDtos {

    public enum When { UPCOMING, PAST }

    public record BeddingForm(
            @NotNull LocalDate date,
            @Size(max = 500) String note) {}
    public record BeddingItem(Long id, LocalDate date, String note) {}
    public record StudentBeddingItem(LocalDate date, String note) {}
}
