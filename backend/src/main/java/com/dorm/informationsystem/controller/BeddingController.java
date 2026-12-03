package com.dorm.informationsystem.controller;

import com.dorm.informationsystem.dto.BeddingDtos.*;
import com.dorm.informationsystem.dto.PageResult;
import com.dorm.informationsystem.service.BeddingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/bedding")
@RequiredArgsConstructor
public class BeddingController {

    private final BeddingService service;

    @GetMapping
    public PageResult<BeddingItem> list(@RequestParam(defaultValue = "UPCOMING") When when,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "20") int size) {
        return service.list(when, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BeddingItem create(@Valid @RequestBody BeddingForm body) {
        return service.create(body);
    }

    @PutMapping("/{id}")
    public BeddingItem update(@PathVariable Long id, @Valid @RequestBody BeddingForm body) {
        return service.update(id, body);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}