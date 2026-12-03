package com.dorm.informationsystem.repository;

import com.dorm.informationsystem.entity.Announcement;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AnnouncementRepository extends JpaRepository<Announcement, Long> {
}
