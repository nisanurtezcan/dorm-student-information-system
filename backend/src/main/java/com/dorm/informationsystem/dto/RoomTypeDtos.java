package com.dorm.informationsystem.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;

public class RoomTypeDtos {

    public record PriceTier(@Min(1) @Max(8) int occupants,
                            @NotNull @DecimalMin("0") BigDecimal monthlyPrice,
                            @NotNull @DecimalMin("0") BigDecimal deposit) {}

    public record RoomTypeRequest(
            @NotBlank @Size(max = 100) String name,
            @Min(1) @Max(8) int capacity,
            @Size(max = 500) String description,
            @NotEmpty @Valid List<PriceTier> prices) {}
    public record RoomTypeResponse(Long id, String name, int capacity, String description,
                                   List<PriceTier> prices, long roomCount) {}
}