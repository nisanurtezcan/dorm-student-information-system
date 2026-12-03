package com.dorm.informationsystem.repository;

import com.dorm.informationsystem.entity.Student;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {

    @EntityGraph(attributePaths = "user")
    List<Student> findAllByOrderByLastNameAscFirstNameAsc();

    @EntityGraph(attributePaths = "user")
    List<Student> findAllByIdIn(Collection<Long> ids);

    Optional<Student> findByUserId(Long userId);

    /** [status, gender, count] over every student record (gender may be null) */
    @Query("""
            select s.status, s.gender, count(s) from Student s
            group by s.status, s.gender""")
    List<Object[]> countByStatusAndGender();

    boolean existsByStudentNo(String studentNo);
    boolean existsByStudentNoAndIdNot(String studentNo, Long id);
}