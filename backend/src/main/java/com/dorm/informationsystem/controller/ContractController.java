package com.dorm.informationsystem.controller;

import com.dorm.informationsystem.dto.ContractDtos.*;
import com.dorm.informationsystem.entity.Gender;
import com.dorm.informationsystem.service.ContractService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/contracts")
@RequiredArgsConstructor
public class ContractController {

    private final ContractService contractService;

    @GetMapping
    public List<ContractResponse> list(@RequestParam(required = false) Long studentId) {
        return contractService.listForStaff(studentId);
    }

    @GetMapping("/available-rooms")
    public List<AvailableRoom> availableRooms(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam Gender gender,
            @RequestParam(required = false) Integer level,
            @RequestParam(defaultValue = "false") boolean ignoreGender,
            @RequestParam(required = false) Long excludeContractId) {
        return contractService.availableRooms(from, to, gender, level, ignoreGender, excludeContractId);
    }

    @GetMapping("/occupancy")
    public List<Occupant> occupancy(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return contractService.occupancy(date);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ContractResponse create(@Valid @RequestBody ContractRequest request) {
        return contractService.create(request);
    }

    @PutMapping("/{id}")
    public ContractResponse update(@PathVariable Long id, @Valid @RequestBody ContractRequest request) {
        return contractService.update(id, request);
    }

    @PostMapping("/{id}/sign")
    public ContractResponse sign(@PathVariable Long id, @RequestBody(required = false) DateRequest body) {
        return contractService.sign(id, body == null ? null : body.date());
    }

    @PostMapping("/{id}/terminate")
    public ContractResponse terminate(@PathVariable Long id, @RequestBody(required = false) DateRequest body) {
        return contractService.terminate(id, body == null ? null : body.date());
    }

    @PostMapping("/{id}/cancel")
    public ContractResponse cancel(@PathVariable Long id) {
        return contractService.cancel(id);
    }

    @PostMapping("/{id}/transfer")
    public ContractResponse transfer(@PathVariable Long id, @Valid @RequestBody TransferRequest body) {
        return contractService.transfer(id, body.roomId(), body.date());
    }
}