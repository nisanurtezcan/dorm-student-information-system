package com.dorm.informationsystem.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "room_type")
@Getter @Setter @NoArgsConstructor
public class RoomType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private int capacity;
    private String description;

    @OneToMany(mappedBy = "roomType", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("occupants ASC")
    private List<RoomTypePrice> prices = new ArrayList<>();

    /** Price tier for this many people, or null if the tier is not offered. */
    public RoomTypePrice priceFor(int occupants) {
        for (RoomTypePrice p : prices) {
            if (p.getOccupants() == occupants) return p;
        }
        return null;
    }
}