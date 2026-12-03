package com.dorm.informationsystem.repository;

import com.dorm.informationsystem.entity.MaintenanceRequest;
import com.dorm.informationsystem.entity.MaintenanceStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MaintenanceRequestRepository extends JpaRepository<MaintenanceRequest, Long> {

    // the student and the room come in the same query (no N+1 in the lists)
    @Override
    @EntityGraph(attributePaths = {"student", "room", "room.building"})
    Page<MaintenanceRequest> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"student", "room", "room.building"})
    Page<MaintenanceRequest> findByStatus(MaintenanceStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"student", "room", "room.building"})
    Page<MaintenanceRequest> findByStudentId(Long studentId, Pageable pageable);

    @Modifying
    @Query("delete from MaintenanceRequest m where m.student.id = :studentId")
    void deleteByStudentId(@Param("studentId") Long studentId);
}
