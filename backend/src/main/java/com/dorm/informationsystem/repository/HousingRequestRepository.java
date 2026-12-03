package com.dorm.informationsystem.repository;

import com.dorm.informationsystem.entity.HousingRequest;
import com.dorm.informationsystem.entity.RequestStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface HousingRequestRepository extends JpaRepository<HousingRequest, Long> {

    @Override
    @EntityGraph(attributePaths = {"student", "roomType"})
    Page<HousingRequest> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"student", "roomType"})
    Page<HousingRequest> findByStatus(RequestStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"student", "roomType", "roommates"})
    List<HousingRequest> findAllByIdIn(Collection<Long> ids);

    @EntityGraph(attributePaths = {"student", "roomType", "roommates"})
    Optional<HousingRequest> findDetailedById(Long id);

    @EntityGraph(attributePaths = {"student", "roomType", "roommates"})
    List<HousingRequest> findByStudentIdOrderByCreatedAtDesc(Long studentId);

    boolean existsByStudentIdAndStatus(Long studentId, RequestStatus status);

    /** The request(s) that produced this contract through automatic assignment. */
    @EntityGraph(attributePaths = "student")
    List<HousingRequest> findByContractIdAndStatus(Long contractId, RequestStatus status);

    // ---------- deleting a student ----------

    /** Removes the student from the roommate wishes of other students' requests. */
    @Modifying
    @Query(value = "delete from housing_request_roommate where student_id = :studentId", nativeQuery = true)
    void removeAsRoommate(@Param("studentId") Long studentId);

    /** The student's own requests (their roommate rows are removed by ON DELETE CASCADE). */
    @Modifying
    @Query(value = "delete from housing_request where student_id = :studentId", nativeQuery = true)
    void deleteByStudentId(@Param("studentId") Long studentId);
}
