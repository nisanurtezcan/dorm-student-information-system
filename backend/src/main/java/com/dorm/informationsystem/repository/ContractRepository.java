package com.dorm.informationsystem.repository;

import com.dorm.informationsystem.entity.Contract;
import com.dorm.informationsystem.entity.ContractStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface ContractRepository extends JpaRepository<Contract, Long> {

    List<Contract> findByStatusAndEndDateBefore(ContractStatus status, LocalDate date);

    boolean existsByStudentIdAndStatusIn(Long studentId, Collection<ContractStatus> statuses);

    /** The last day of the student's latest stay with one of these statuses (null = none). */
    @Query("select max(c.endDate) from Contract c where c.student.id = :studentId and c.status in :statuses")
    LocalDate findLastEndDate(@Param("studentId") Long studentId, @Param("statuses") Collection<ContractStatus> statuses);

    boolean existsByStudentIdAndStatusInAndEndDateGreaterThanEqual(
            Long studentId, Collection<ContractStatus> statuses, LocalDate date);

    @Query("""
            select c from Contract c
            join fetch c.student join fetch c.room r join fetch r.building
            order by c.startDate desc, c.id desc""")
    List<Contract> findAllDetailed();

    @Query("""
            select c from Contract c
            join fetch c.student join fetch c.room r join fetch r.building
            where c.student.id = :studentId
            order by c.startDate desc, c.id desc""")
    List<Contract> findByStudentDetailed(@Param("studentId") Long studentId);

    // Contracts that overlap [from, to] (both ends included)
    @Query("""
            select c from Contract c
            join fetch c.student join fetch c.room r join fetch r.building
            where c.status in :statuses and c.startDate <= :to and c.endDate >= :from""")
    List<Contract> findOverlapping(@Param("from") LocalDate from, @Param("to") LocalDate to,
                                   @Param("statuses") Collection<ContractStatus> statuses);

    @Query("""
            select count(c) > 0 from Contract c
            where c.student.id = :studentId and c.status in :statuses
              and c.startDate <= :to and c.endDate >= :from""")
    boolean studentHasOverlap(@Param("studentId") Long studentId, @Param("from") LocalDate from,
                              @Param("to") LocalDate to, @Param("statuses") Collection<ContractStatus> statuses);

    /** Same as studentHasOverlap, but ignores one contract (the draft being edited). */
    @Query("""
            select count(c) > 0 from Contract c
            where c.student.id = :studentId and c.id <> :exceptId and c.status in :statuses
              and c.startDate <= :to and c.endDate >= :from""")
    boolean studentHasOverlapExcept(@Param("studentId") Long studentId, @Param("exceptId") Long exceptId,
                                    @Param("from") LocalDate from, @Param("to") LocalDate to,
                                    @Param("statuses") Collection<ContractStatus> statuses);


    @Query("""
            select count(c) from Contract c
            where c.room.id in :roomIds and c.status in :statuses and c.endDate >= :since""")
    long countAffected(@Param("roomIds") Collection<Long> roomIds,
                       @Param("statuses") Collection<ContractStatus> statuses,
                       @Param("since") LocalDate since);


    /** Contracts that have already started (any of the given statuses), the latest end date first. */
    @Query("""
            select c from Contract c
            join fetch c.room r join fetch r.building
            where c.student.id = :studentId and c.status in :statuses and c.startDate <= :today
            order by c.endDate desc, c.id desc""")
    List<Contract> findStartedByStudent(@Param("studentId") Long studentId, @Param("today") LocalDate today,
                                        @Param("statuses") Collection<ContractStatus> statuses);

    @Query("""
            select c from Contract c
            join fetch c.student join fetch c.room r join fetch r.building
            where r.id = :roomId and c.status in :statuses
              and c.startDate <= :to and c.endDate >= :from""")
    List<Contract> findOverlappingInRoom(@Param("roomId") Long roomId, @Param("from") LocalDate from,
                                         @Param("to") LocalDate to,
                                         @Param("statuses") Collection<ContractStatus> statuses);

    @Query("""
            select c from Contract c
            join fetch c.student join fetch c.room r join fetch r.building
            where r.id in :roomIds and c.status in :statuses""")
    List<Contract> findByRoomIdsAndStatuses(@Param("roomIds") Collection<Long> roomIds,
                                            @Param("statuses") Collection<ContractStatus> statuses);

    /** The contract a room transfer created from this one (normally at most one). */
    List<Contract> findByTransferredFromId(Long contractId);

    // ---------- deleting a student ----------

    /** Removes the links between a student's contracts (room transfers) so they can be deleted. */
    @Modifying
    @Query("update Contract c set c.transferredFromId = null where c.student.id = :studentId")
    void unlinkTransfers(@Param("studentId") Long studentId);

    @Modifying
    @Query("delete from Contract c where c.student.id = :studentId")
    void deleteByStudentId(@Param("studentId") Long studentId);
}
