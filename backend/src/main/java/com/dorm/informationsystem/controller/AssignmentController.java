package com.dorm.informationsystem.controller;

import com.dorm.informationsystem.dto.AssignmentDtos.*;
import com.dorm.informationsystem.service.AssignmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/assignment")
@RequiredArgsConstructor
public class AssignmentController {

    private final AssignmentService service;

    @PostMapping("/preview")
    public PreviewResponse preview(@Valid @RequestBody PreviewRequest body) {
        return service.preview(body);}

    @PostMapping("/confirm")
    public ConfirmResult confirm(@Valid @RequestBody ConfirmRequest body) {
        return service.confirm(body);}
}