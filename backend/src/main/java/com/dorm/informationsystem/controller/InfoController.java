package com.dorm.informationsystem.controller;

import com.dorm.informationsystem.dto.InfoDtos.*;
import com.dorm.informationsystem.service.InfoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/info")
@RequiredArgsConstructor
public class InfoController {

    private final InfoService service;

    @GetMapping
    public List<InfoItemResponse> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InfoItemResponse create(@Valid @RequestBody InfoForm body) {
        return service.create(body);
    }

    @PutMapping("/{id}")
    public InfoItemResponse update(@PathVariable Long id, @Valid @RequestBody InfoForm body) {
        return service.update(id, body);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}