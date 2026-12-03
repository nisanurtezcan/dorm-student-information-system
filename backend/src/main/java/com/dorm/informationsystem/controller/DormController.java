package com.dorm.informationsystem.controller;

import com.dorm.informationsystem.dto.DormDtos.*;
import com.dorm.informationsystem.service.DormService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/dorm")
@RequiredArgsConstructor
public class DormController {

    private final DormService dormService;

    @GetMapping
    public ResponseEntity<DormResponse> get() {
        DormResponse dorm = dormService.get();
        if (dorm == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(dorm);}

    @PostMapping("/rooms/status")
    public RoomStatusResult roomStatus(@Valid @RequestBody RoomStatusRequest request) {
        return dormService.setRoomStatus(request);}
}