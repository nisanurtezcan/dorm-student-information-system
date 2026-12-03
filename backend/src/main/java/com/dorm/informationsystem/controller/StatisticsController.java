package com.dorm.informationsystem.controller;

import com.dorm.informationsystem.dto.StatisticsDtos.DebtFilter;
import com.dorm.informationsystem.dto.StatisticsDtos.DebtReport;
import com.dorm.informationsystem.dto.StatisticsDtos.StudentCounts;
import com.dorm.informationsystem.service.StatisticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/statistics")
@RequiredArgsConstructor
public class StatisticsController {

    private final StatisticsService service;

    @GetMapping("/students")
    public StudentCounts students() {
        return service.students();}

    @GetMapping("/debt")
    public DebtReport debt(@RequestParam(defaultValue = "ALL") DebtFilter filter) {
        return service.debt(filter);
    }
}