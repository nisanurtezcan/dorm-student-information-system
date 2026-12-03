package com.dorm.informationsystem.controller;

import com.dorm.informationsystem.dto.InstallmentDtos.*;
import com.dorm.informationsystem.security.AuthUser;
import com.dorm.informationsystem.service.InstallmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class InstallmentController {

    private final InstallmentService service;

    @GetMapping("/api/students/{studentId}/installments")
    public List<InstallmentResponse> list(@PathVariable Long studentId) {
        return service.listForStudent(studentId, true);}

    @PostMapping("/api/installments/{id}/pay")
    public InstallmentResponse pay(@PathVariable Long id, @Valid @RequestBody PayRequest body,
                                   @AuthenticationPrincipal AuthUser user) {
        return service.pay(id, body, user.email());
    }

    @PostMapping("/api/installments/{id}/unpay")
    public InstallmentResponse unpay(@PathVariable Long id) {
        return service.unpay(id);}
}