package com.dorm.informationsystem.controller;

import com.dorm.informationsystem.dto.MaintenanceDtos.MaintenanceItem;
import com.dorm.informationsystem.dto.MaintenanceDtos.StatusRequest;
import com.dorm.informationsystem.dto.PageResult;
import com.dorm.informationsystem.entity.MaintenanceStatus;
import com.dorm.informationsystem.service.MaintenanceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class MaintenanceController {

    private final MaintenanceService service;

    @GetMapping("/api/maintenance")
    public PageResult<MaintenanceItem> list(
            @RequestParam(required = false) MaintenanceStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.listForStaff(status, page, size);
    }

    @PostMapping("/api/maintenance/{id}/status")
    public MaintenanceItem setStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest body) {
        return service.setStatus(id, body);
    }

    @GetMapping("/api/students/{studentId}/maintenance")
    public List<MaintenanceItem> forStudent(@PathVariable Long studentId) {
        return service.listForStudentId(studentId);
    }
}