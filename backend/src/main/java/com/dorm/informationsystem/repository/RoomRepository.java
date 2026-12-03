package com.dorm.informationsystem.repository;

import com.dorm.informationsystem.entity.Room;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RoomRepository extends JpaRepository<Room, Long> {

    @Query("select r from Room r join fetch r.building b order by b.name, r.floorNo, r.roomNumber")
    List<Room> findAllWithBuilding();

    /**
     * Reads the room and locks its row until the transaction ends (SELECT ... FOR UPDATE).
     * Used before a contract is saved, so two managers cannot fill the same bed at the same time:
     * the second one waits, then sees the first contract in the availability check.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Room r where r.id = :id")
    Optional<Room> findByIdForUpdate(@Param("id") Long id);

    long countByRoomTypeId(Long roomTypeId);

    @Query("select r.roomType.id, count(r) from Room r group by r.roomType.id")
    List<Object[]> countRoomsByType();
}