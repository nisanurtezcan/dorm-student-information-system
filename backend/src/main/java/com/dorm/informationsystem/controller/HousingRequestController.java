package com.dorm.informationsystem.controller;

import com.dorm.informationsystem.dto.HousingDtos.*;
import com.dorm.informationsystem.dto.PageResult;
import com.dorm.informationsystem.entity.RequestStatus;
import com.dorm.informationsystem.service.HousingRequestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * Housing requests of the management (see SecurityConfig).
 *
 * <p>The manager enters requests here. Students send their own request from the portal
 * ({@code /api/me/housing-requests}) with the stay dates, a room type and a note; the manager adds the
 * roommates by editing the request and approves the room matching.</p>
 */
@RestController
@RequestMapping("/api/housing-requests")
@RequiredArgsConstructor
public class HousingRequestController {

    private final HousingRequestService service;

    @GetMapping
    public PageResult<RequestItem> list(@RequestParam(required = false) RequestStatus status,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "200") int size) {
        return service.list(status, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RequestItem create(@Valid @RequestBody RequestForm body) {
        return service.create(body);
    }

    @PutMapping("/{id}")
    public RequestItem update(@PathVariable Long id, @Valid @RequestBody RequestForm body) {
        return service.update(id, body);
    }

    @PostMapping("/{id}/cancel")
    public RequestItem cancel(@PathVariable Long id) {
        return service.cancel(id);
    }
}