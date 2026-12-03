package com.dorm.informationsystem.controller;

import com.dorm.informationsystem.dto.AnnouncementDtos.*;
import com.dorm.informationsystem.dto.PageResult;
import com.dorm.informationsystem.security.AuthUser;
import com.dorm.informationsystem.service.AnnouncementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/announcements")
@RequiredArgsConstructor
public class AnnouncementController {

    private final AnnouncementService service;

    @GetMapping
    public PageResult<AnnouncementItem> list(@RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "20") int size) {
        return service.list(page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AnnouncementItem create(@Valid @RequestBody AnnouncementForm body, @AuthenticationPrincipal AuthUser user) {
        return service.create(body, user.email());
    }

    @PutMapping("/{id}")
    public AnnouncementItem update(@PathVariable Long id, @Valid @RequestBody AnnouncementForm body) {
        return service.update(id, body);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
