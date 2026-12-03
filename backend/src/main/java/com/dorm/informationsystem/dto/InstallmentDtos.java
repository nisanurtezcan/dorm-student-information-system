package com.dorm.informationsystem.dto;

import com.dorm.informationsystem.entity.PaymentMethod;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

public class InstallmentDtos {

    public enum PaymentState { PAID, PENDING, OVERDUE, CANCELLED }

    //receivedBy: only the manager sees it, the student gets null
    public record InstallmentResponse(
            Long id, Long contractId, String roomLabel,
            LocalDate periodStart, LocalDate periodEnd, LocalDate dueDate, BigDecimal amount,
            PaymentState state, LocalDate paidAt, String paidBy, PaymentMethod method, String note,
            String receivedBy) {}

    public record PayRequest(
            @NotBlank String paidBy,
            @NotNull PaymentMethod method,
            LocalDate paidAt,
            String note) {}

}