package com.dorm.informationsystem.repository;

import com.dorm.informationsystem.entity.InfoItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InfoItemRepository extends JpaRepository<InfoItem, Long> {

    List<InfoItem> findAllByOrderByIdAsc();
}
