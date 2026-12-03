package com.dorm.informationsystem.service;

import com.dorm.informationsystem.dto.StudentDtos.*;
import com.dorm.informationsystem.entity.*;
import com.dorm.informationsystem.repository.*;
import com.dorm.informationsystem.service.StudentFileParser.ParsedRow;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.*;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class StudentService {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final StudentRepository studentRepository;
    private final AppUserRepository userRepository;
    private final StudentFileParser fileParser;
    private final InvitationTokenRepository tokenRepository;
    private final ContractService contractService;
    private final ContractRepository contractRepository;
    private final RentInstallmentRepository installmentRepository;
    private final HousingRequestRepository housingRequestRepository;
    private final MaintenanceRequestRepository maintenanceRepository;

    @Transactional(readOnly = true)
    public List<StudentResponse> list() {
        List<StudentResponse> result = new ArrayList<>();
        for (Student s : studentRepository.findAllByOrderByLastNameAscFirstNameAsc()) {
            result.add(toResponse(s));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public StudentResponse get(Long id) {
        return toResponse(find(id));
    }

    @Transactional
    public StudentResponse create(StudentRequest req) {
        String email = normalizeEmail(req.email());
        String studentNo = blankToNull(req.studentNo());

        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("An account with this email already exists: " + email);
        }
        if (studentNo != null && studentRepository.existsByStudentNo(studentNo)) {
            throw new IllegalArgumentException("This student number is already registered: " + studentNo);
        }

        Student s = build(req.firstName().trim(), req.lastName().trim(), email,
                blankToNull(req.phone()), blankToNull(req.address()), studentNo, req.gender());
        studentRepository.save(s);
        return toResponse(s);
    }

    @Transactional
    public StudentResponse update(Long id, StudentRequest req) {
        Student s = find(id);
        AppUser user = s.getUser();
        String email = normalizeEmail(req.email());
        String studentNo = blankToNull(req.studentNo());

        if (userRepository.existsByEmailAndIdNot(email, user.getId())) {
            throw new IllegalArgumentException("This email is used by another account: " + email);
        }
        if (studentNo != null && studentRepository.existsByStudentNoAndIdNot(studentNo, id)) {
            throw new IllegalArgumentException("This student number belongs to another student: " + studentNo);
        }

        if (!email.equals(user.getEmail())) {
            if (user.getActivatedAt() != null) {
                throw new IllegalArgumentException(
                        "This account is active. To change the email, use 'Reset account' first, then send an invitation to the new address.");
            }
            // links sent to the old (wrong) address stop working
            tokenRepository.deleteAllByUserId(user.getId());
            user.setEmail(email);
            user.setInvitedAt(null);
        }

        s.setFirstName(req.firstName().trim());
        s.setLastName(req.lastName().trim());
        s.setPhone(blankToNull(req.phone()));
        s.setAddress(blankToNull(req.address()));
        s.setStudentNo(studentNo);

        // A gender correction is always allowed, but room conflicts are reported to the manager
        String warning = null;
        if (s.getGender() != req.gender()) {
            s.setGender(req.gender());
            List<String> conflicts = req.gender() == null ? List.of() : contractService.genderConflicts(id);
            if (!conflicts.isEmpty()) {
                warning = "Saved. The student now shares a room with a student of another gender: "
                        + String.join(", ", conflicts)
                        + ". Edit the draft or move the student to a suitable room on the Contracts page.";
            }
        }
        StudentResponse r = toResponse(s);
        return new StudentResponse(r.id(), r.firstName(), r.lastName(), r.email(), r.phone(), r.address(),
                r.studentNo(), r.gender(), r.status(), r.accountStatus(), warning);
    }

    /** Resets the account: the password and all invitation links are removed, the account is NOT_INVITED again. */
    @Transactional
    public StudentResponse resetAccount(Long id) {
        Student s = find(id);
        AppUser u = s.getUser();
        tokenRepository.deleteAllByUserId(u.getId());
        u.setPasswordHash(null);
        u.setActivatedAt(null);
        u.setTokenVersion(u.getTokenVersion() + 1);
        u.setInvitedAt(null);
        return toResponse(s);
    }

    /**
     * Deletes the student completely (personal data, account, contracts, rent history, requests and reports).
     * Not possible while the student still lives in the dorm or has a current contract or unpaid rent.
     */
    @Transactional
    public void delete(Long id) {
        Student s = find(id);
        LocalDate today = LocalDate.now();
        if (contractRepository.existsByStudentIdAndStatusIn(id, List.of(ContractStatus.DRAFT, ContractStatus.ACTIVE))
                || contractRepository.existsByStudentIdAndStatusInAndEndDateGreaterThanEqual(
                        id, List.of(ContractStatus.TERMINATED), today)) {
            throw new IllegalArgumentException("This student has a current contract. End or cancel it first.");
        }
        if (installmentRepository.existsByContractStudentIdAndStatus(id, InstallmentStatus.UNPAID)) {
            throw new IllegalArgumentException("This student has unpaid rent. Record or settle it first.");
        }

        // children first, then the student (the account is deleted together with the student)
        housingRequestRepository.removeAsRoommate(id);
        housingRequestRepository.deleteByStudentId(id);
        installmentRepository.deleteForStudent(id);
        contractRepository.unlinkTransfers(id);
        contractRepository.deleteByStudentId(id);
        maintenanceRepository.deleteByStudentId(id);
        tokenRepository.deleteAllByUserId(s.getUser().getId());
        studentRepository.delete(s);
    }

    /**
     * All or nothing: every row is validated first. If any row has an error, nobody is saved
     * and the errors are returned, so the corrected file can be uploaded again as it is.
     */
    @Transactional
    public ImportResult importFile(MultipartFile file) {
        List<ParsedRow> rows = fileParser.parse(file);
        if (rows.isEmpty()) throw new IllegalArgumentException("The file has no student rows.");

        List<ImportError> errors = new ArrayList<>();
        List<Student> valid = new ArrayList<>();
        Set<String> seenEmails = new HashSet<>();
        Set<String> seenNos = new HashSet<>();

        // 1) validate every row, nothing is saved here
        for (ParsedRow row : rows) {
            try {
                Map<String, String> v = row.values();
                String first = required(v, "firstName", "First name");
                String last = required(v, "lastName", "Last name");
                String email = normalizeEmail(required(v, "email", "Email"));
                if (!EMAIL.matcher(email).matches()) {
                    throw new IllegalArgumentException("Invalid email: " + email);
                }
                String studentNo = blankToNull(v.get("studentNo"));
                Gender gender = parseGender(v.get("gender"));

                if (!seenEmails.add(email)) {
                    throw new IllegalArgumentException("Email repeated in the file: " + email);
                }
                if (userRepository.existsByEmail(email)) {
                    throw new IllegalArgumentException("Email already registered: " + email);
                }
                if (studentNo != null && !seenNos.add(studentNo)) {
                    throw new IllegalArgumentException("Student number repeated in the file: " + studentNo);
                }
                if (studentNo != null && studentRepository.existsByStudentNo(studentNo)) {
                    throw new IllegalArgumentException("Student number already registered: " + studentNo);
                }

                valid.add(build(first, last, email, blankToNull(v.get("phone")),
                        blankToNull(v.get("address")), studentNo, gender));
            } catch (IllegalArgumentException e) {
                errors.add(new ImportError(row.rowNumber(), e.getMessage()));
            }
        }

        // 2) save only if the whole file is valid
        if (!errors.isEmpty()) {
            return new ImportResult(rows.size(), 0, List.of(), errors);
        }
        studentRepository.saveAll(valid);
        List<Long> createdIds = new ArrayList<>();
        for (Student s : valid) createdIds.add(s.getId());
        return new ImportResult(rows.size(), createdIds.size(), createdIds, errors);
    }

    // ---------- helpers ----------

    /** The account starts without a password; the student sets it when accepting the invitation. */
    private Student build(String first, String last, String email, String phone, String address,
                          String studentNo, Gender gender) {
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setPasswordHash(null);
        user.setRole(Role.STUDENT);

        Student s = new Student();
        s.setUser(user);
        s.setFirstName(first);
        s.setLastName(last);
        s.setPhone(phone);
        s.setAddress(address);
        s.setStudentNo(studentNo);
        s.setGender(gender);
        s.setStatus(StudentStatus.PROSPECT);
        return s;
    }

    private Student find(Long id) {
        return studentRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Student not found: " + id));
    }

    private StudentResponse toResponse(Student s) {
        return new StudentResponse(s.getId(), s.getFirstName(), s.getLastName(), s.getUser().getEmail(),
                s.getPhone(), s.getAddress(), s.getStudentNo(), s.getGender(), s.getStatus(),
                accountStatus(s.getUser()), null);
    }

    private AccountStatus accountStatus(AppUser u) {
        if (u.getActivatedAt() != null) return AccountStatus.ACTIVE;
        return u.getInvitedAt() != null ? AccountStatus.INVITED : AccountStatus.NOT_INVITED;
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }

    private String required(Map<String, String> v, String key, String label) {
        String val = v.get(key);
        if (val == null || val.isBlank()) throw new IllegalArgumentException(label + " cannot be empty.");
        return val.trim();
    }

    private Gender parseGender(String raw) {
        if (raw == null || raw.isBlank()) return null;
        return switch (StudentFileParser.normalize(raw)) {
            case "male", "m", "erkek", "e", "man", "bay" -> Gender.MALE;
            case "female", "f", "kadin", "kiz", "k", "woman", "bayan" -> Gender.FEMALE;
            default -> throw new IllegalArgumentException("Gender not recognised: " + raw);
        };
    }
}