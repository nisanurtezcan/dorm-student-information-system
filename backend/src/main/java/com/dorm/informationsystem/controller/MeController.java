package com.dorm.informationsystem.controller;

import com.dorm.informationsystem.dto.AnnouncementDtos.StudentAnnouncement;
import com.dorm.informationsystem.dto.BeddingDtos.StudentBeddingItem;
import com.dorm.informationsystem.dto.HousingDtos.RequestItem;
import com.dorm.informationsystem.dto.HousingDtos.StudentRequestForm;
import com.dorm.informationsystem.dto.InfoDtos.InfoItemResponse;
import com.dorm.informationsystem.dto.InstallmentDtos.InstallmentResponse;
import com.dorm.informationsystem.dto.MaintenanceDtos.*;
import com.dorm.informationsystem.dto.MeDtos.MyContract;
import com.dorm.informationsystem.dto.PageResult;
import com.dorm.informationsystem.dto.RoomTypeDtos.RoomTypeResponse;
import com.dorm.informationsystem.dto.StudentDtos.StudentResponse;
import com.dorm.informationsystem.security.AuthUser;
import com.dorm.informationsystem.service.AnnouncementService;
import com.dorm.informationsystem.service.BeddingService;
import com.dorm.informationsystem.service.HousingRequestService;
import com.dorm.informationsystem.service.InfoService;
import com.dorm.informationsystem.service.MaintenanceService;
import com.dorm.informationsystem.service.MeService;
import com.dorm.informationsystem.service.RoomTypeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class MeController {

    private final MeService meService;
    private final MaintenanceService maintenanceService;
    private final HousingRequestService housingRequestService;
    private final RoomTypeService roomTypeService;
    private final AnnouncementService announcementService;
    private final InfoService infoService;
    private final BeddingService beddingService;

    @GetMapping("/profile")
    public StudentResponse profile(@AuthenticationPrincipal AuthUser user) {
        return meService.profile(user.id());
    }

    @GetMapping("/contracts")
    public List<MyContract> contracts(@AuthenticationPrincipal AuthUser user) {
        return meService.contracts(user.id());
    }

    @GetMapping("/installments")
    public List<InstallmentResponse> installments(@AuthenticationPrincipal AuthUser user) {
        return meService.installments(user.id());
    }

    @GetMapping("/maintenance")
    public PageResult<MaintenanceItem> maintenance(
            @AuthenticationPrincipal AuthUser user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return maintenanceService.listForStudent(user.id(), page, size);
    }

    @PostMapping("/maintenance")
    @ResponseStatus(HttpStatus.CREATED)
    public MaintenanceItem report(@AuthenticationPrincipal AuthUser user,
                                  @Valid @RequestBody CreateRequest body) {
        return maintenanceService.create(user.id(), body);
    }

    @GetMapping("/housing-requests")
    public List<RequestItem> housingRequests(@AuthenticationPrincipal AuthUser user) {
        return housingRequestService.listMine(user.id());
    }

    /** Room types the student can choose from in a housing request. */
    @GetMapping("/housing-requests/room-types")
    public List<RoomTypeResponse> housingRoomTypes() {
        return roomTypeService.list();
    }

    @PostMapping("/housing-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public RequestItem sendHousingRequest(@AuthenticationPrincipal AuthUser user,
                                          @Valid @RequestBody StudentRequestForm body) {
        return housingRequestService.createMine(user.id(), body);
    }

    // ---------- dorm content (read only) ----------

    @GetMapping("/announcements")
    public List<StudentAnnouncement> myAnnouncements() {
        return announcementService.forStudents();
    }

    @GetMapping("/info")
    public List<InfoItemResponse> myInfo() {
        return infoService.list();
    }

    @GetMapping("/bedding")
    public List<StudentBeddingItem> myBedding() {
        return beddingService.upcomingForStudents();
    }
}
