package com.dorm.informationsystem.repository;

import com.dorm.informationsystem.entity.Dorm;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DormRepository extends JpaRepository<Dorm, Long> {
}