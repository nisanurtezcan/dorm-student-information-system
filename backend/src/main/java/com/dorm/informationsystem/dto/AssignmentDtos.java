package com.dorm.informationsystem.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class AssignmentDtos {

    public record PreviewRequest(@NotEmpty List<Long> requestIds, List<Long> buildingIds,
                                 List<Integer> floorNos) {}

    public record PlacementItem(Long requestId, Long studentId, String studentName,
                                Long roomId, String roomLabel, String buildingName, int floorNo,
                                String roomTypeName, int level,
                                LocalDate startDate, LocalDate endDate,
                                BigDecimal monthlyRent, BigDecimal depositAmount, int unitNo) {}

    public record UnplacedItem(Long requestId, String studentName, String reason) {}

    public record PreviewResponse(List<PlacementItem> placements,
                                  List<UnplacedItem> unplaced, List<String> warnings) {}

    public record AssignmentItem(@NotNull Long requestId, @NotNull Long roomId) {}

    public record ConfirmRequest(@NotEmpty @Valid List<AssignmentItem> assignments) {}

    public record ConfirmResult(int created) {}
}