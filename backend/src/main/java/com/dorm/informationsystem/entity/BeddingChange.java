package com.dorm.informationsystem.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** A bedding change date. It always applies to the whole dormitory. */
@Entity
@Table(name = "bedding_change")
@Getter @Setter @NoArgsConstructor
public class BeddingChange {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private LocalDate changeDate;
    private String note;
    private LocalDateTime createdAt = LocalDateTime.now();
}
