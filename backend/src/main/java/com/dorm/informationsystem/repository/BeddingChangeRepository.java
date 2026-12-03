package com.dorm.informationsystem.repository;

import com.dorm.informationsystem.entity.BeddingChange;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface BeddingChangeRepository extends JpaRepository<BeddingChange, Long> {

    Page<BeddingChange> findByChangeDateGreaterThanEqual(LocalDate date, Pageable pageable);

    Page<BeddingChange> findByChangeDateLessThan(LocalDate date, Pageable pageable);

    boolean existsByChangeDate(LocalDate date);

    boolean existsByChangeDateAndIdNot(LocalDate date, Long id);

    List<BeddingChange> findByChangeDateGreaterThanEqualOrderByChangeDateAsc(LocalDate date);
}
