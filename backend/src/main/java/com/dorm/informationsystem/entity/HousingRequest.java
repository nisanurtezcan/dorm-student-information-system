package com.dorm.informationsystem.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "housing_request")
@Getter @Setter @NoArgsConstructor
public class HousingRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id")
    private Student student;

    private LocalDate startDate;
    private LocalDate endDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_type_id")
    private RoomType roomType; // null = fark etmez

    private Integer occupancyLevel; // null = standard (room full)

    @ManyToMany
    @JoinTable(name = "housing_request_roommate",
            joinColumns = @JoinColumn(name = "request_id"),
            inverseJoinColumns = @JoinColumn(name = "student_id"))
    @BatchSize(size = 100)
    private Set<Student> roommates = new HashSet<>();

    private String note;
    private boolean createdByStudent = false; // sent by the student from the portal, otherwise entered by the manager

    @Enumerated(EnumType.STRING)
    private RequestStatus status = RequestStatus.PENDING;

    private Long contractId;
    private LocalDateTime createdAt = LocalDateTime.now();
}