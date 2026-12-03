package com.dorm.informationsystem.repository;

import com.dorm.informationsystem.entity.InstallmentStatus;
import com.dorm.informationsystem.entity.RentInstallment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface RentInstallmentRepository extends JpaRepository<RentInstallment, Long> {

    @Query("""
            select i from RentInstallment i
            join fetch i.contract c join fetch c.room r join fetch r.building
            where c.student.id = :studentId
            order by i.dueDate, i.id""")
    List<RentInstallment> findByStudent(@Param("studentId") Long studentId);

    @Query("""
            select i from RentInstallment i
            join fetch i.contract c join fetch c.student join fetch c.room r join fetch r.building
            where i.id = :id""")
    Optional<RentInstallment> findDetailed(@Param("id") Long id);

    boolean existsByContractId(Long contractId);

    boolean existsByContractStudentIdAndStatus(Long studentId, InstallmentStatus status);

    /** Removes the whole rent history of one student (used when the student is deleted). */
    @Modifying
    @Query("delete from RentInstallment i where i.contract.id in (select c.id from Contract c where c.student.id = :studentId)")
    void deleteForStudent(@Param("studentId") Long studentId);

    List<RentInstallment> findByContractIdAndStatus(Long contractId, InstallmentStatus status);

    List<RentInstallment> findByContractIdAndPeriodStartGreaterThanEqual(Long contractId, LocalDate date);

    List<RentInstallment> findByContractIdAndPeriodStartAfterAndStatus(
            Long contractId, LocalDate date, InstallmentStatus status);

    /** Overdue installments grouped by student:
     *  [id, firstName, lastName, studentNo, phone, email, status, count, sum, oldestDue] */
    @Query("""
            select s.id, s.firstName, s.lastName, s.studentNo, s.phone, u.email, s.status,
                   count(i), sum(i.amount), min(i.dueDate)
            from RentInstallment i join i.contract c join c.student s join s.user u
            where i.status = :unpaid and i.dueDate < :today
            group by s.id, s.firstName, s.lastName, s.studentNo, s.phone, u.email, s.status""")
    List<Object[]> overdueByStudent(@Param("unpaid") InstallmentStatus unpaid, @Param("today") LocalDate today);
}
