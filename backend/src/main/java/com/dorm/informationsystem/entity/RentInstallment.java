package com.dorm.informationsystem.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "rent_installment")
@Getter @Setter @NoArgsConstructor
public class RentInstallment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contract_id")
    private Contract contract;

    private LocalDate periodStart;
    private LocalDate periodEnd;
    private LocalDate dueDate;
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    private InstallmentStatus status = InstallmentStatus.UNPAID;

    private LocalDate paidAt;
    private String paidBy;
    private String receivedBy;

    @Enumerated(EnumType.STRING)
    private PaymentMethod method;

    private String note;
    private LocalDateTime createdAt = LocalDateTime.now();
}