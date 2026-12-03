package com.dorm.informationsystem.dto;

import com.dorm.informationsystem.entity.AccountStatus;
import com.dorm.informationsystem.entity.Gender;
import com.dorm.informationsystem.entity.StudentStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public class StudentDtos {

    public record StudentRequest(
            @NotBlank String firstName,
            @NotBlank String lastName,
            @NotBlank @Email String email,
            String phone,
            String address,
            String studentNo,
            Gender gender) {}

    public record StudentResponse(Long id, String firstName, String lastName, String email, String phone, String address, String studentNo, Gender gender, StudentStatus status, AccountStatus accountStatus, String warning) {} //only set after a save that needs the manager's attention

    public record ImportError(int row, String message) {}

    public record ImportResult(int totalRows, int created,
                               List<Long> studentIds, List<ImportError> errors) {}

    public record InviteRequest(@NotEmpty List<Long> studentIds) {}

    public record InviteFailure(Long studentId, String name, String message) {}

    public record InviteResult(int sent, List<InviteFailure> failures) {}
}