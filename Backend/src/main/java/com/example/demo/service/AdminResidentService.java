package com.example.demo.service;

import com.example.demo.dto.Res02Dtos.PageResult;
import com.example.demo.dto.Res02Dtos.ResidentDetail;
import com.example.demo.dto.Res02Dtos.ResidentMembershipSummary;
import com.example.demo.dto.Res02Dtos.ResidentRequest;
import com.example.demo.dto.Res02Dtos.ResidentSummary;
import com.example.demo.entity.Resident;
import com.example.demo.enums.ResidentStatus;
import com.example.demo.enums.Role;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.validation.BusinessInput;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class AdminResidentService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final ResidentRepository residents;
    private final JdbcTemplate jdbc;
    private final SystemResident systemResident;

    public AdminResidentService(ResidentRepository residents, JdbcTemplate jdbc, SystemResident systemResident) {
        this.residents = residents;
        this.jdbc = jdbc;
        this.systemResident = systemResident;
    }

    @Transactional(readOnly = true)
    public PageResult<ResidentSummary> list(String query, Long apartmentId, Long householdId, ResidentStatus status, int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(BAD_REQUEST, "Thông số phân trang không hợp lệ.");
        }
        String normalizedQuery = query == null ? null : query.trim().toLowerCase(Locale.ROOT);
        LocalDate today = LocalDate.now(BUSINESS_ZONE);

        List<Resident> all = residents.findAll();
        long systemId = systemResident.idOrZero();
        List<ResidentSummary> filtered = all.stream()
                .filter(r -> r.getId() != systemId)
                .filter(r -> status == null || r.getStatus() == status)
                .filter(r -> normalizedQuery == null || normalizedQuery.isEmpty()
                        || (r.getFullName() != null && r.getFullName().toLowerCase(Locale.ROOT).contains(normalizedQuery))
                        || (r.getEmail() != null && r.getEmail().toLowerCase(Locale.ROOT).contains(normalizedQuery))
                        || (r.getPhone() != null && r.getPhone().toLowerCase(Locale.ROOT).contains(normalizedQuery)))
                .map(r -> {
                    List<ResidentMembershipSummary> active = findActiveMemberships(r.getId(), today).stream()
                            .filter(m -> apartmentId == null || apartmentId.equals(m.apartmentId()))
                            .filter(m -> householdId == null || householdId.equals(m.householdId()))
                            .toList();
                    return new ResidentWithMemberships(r, active);
                })
                .filter(rwm -> (apartmentId == null && householdId == null) || !rwm.memberships().isEmpty())
                .sorted((a, b) -> String.valueOf(a.resident().getFullName()).compareToIgnoreCase(String.valueOf(b.resident().getFullName())))
                .map(rwm -> {
                    Resident r = rwm.resident();
                    ResidentMembershipSummary primary = rwm.memberships().isEmpty() ? null : rwm.memberships().get(0);
                    return new ResidentSummary(
                            r.getId(),
                            r.getFullName(),
                            r.getEmail(),
                            r.getPhone(),
                            r.getBirthDate(),
                            r.getBirthYear(),
                            r.getGender(),
                            r.getStatus(),
                            primary == null ? null : primary.apartmentNumber(),
                            primary == null ? null : primary.householdCode()
                    );
                })
                .toList();

        int total = filtered.size();
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / size);
        int fromIndex = Math.min(page * size, total);
        int toIndex = Math.min(fromIndex + size, total);

        return new PageResult<>(filtered.subList(fromIndex, toIndex), page, totalPages, total);
    }

    @Transactional(readOnly = true)
    public ResidentDetail get(long id) {
        systemResident.requireResident(id);
        Resident resident = residents.findById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy hồ sơ nhân khẩu."));
        return toDetail(resident);
    }

    @Transactional
    public ResidentDetail create(ResidentRequest request) {
        return toDetail(residents.save(newResident(request)));
    }

    private Resident newResident(ResidentRequest request) {
        String email = BulkRows.field("email", () -> {
            String normalized = BusinessInput.email(request.email());
            ensureUniqueEmail(normalized, null);
            return normalized;
        });
        BulkRows.field("birthDate", () -> { validateBirthInfo(request.birthDate(), request.birthYear()); return null; });

        Resident resident = new Resident();
        applyRequest(resident, request, email);
        resident.setRole(Role.RESIDENT);
        if (resident.getStatus() == null) {
            resident.setStatus(ResidentStatus.THUONGTRU);
        }
        return resident;
    }

    @Transactional
    public int createMany(List<ResidentRequest> requests, boolean preview) {
        var seen = new java.util.HashSet<String>();
        var prepared = BulkRows.prepare(requests, request -> {
            var resident = newResident(request);
            BulkRows.unique(seen, resident.getEmail(), "email", "Email trùng trong lô.");
            return resident;
        });
        if (!preview) BulkRows.persist(prepared, residents::saveAndFlush);
        return prepared.size();
    }

    @Transactional
    public ResidentDetail update(long id, ResidentRequest request) {
        systemResident.requireResident(id);
        Resident resident = residents.findById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy hồ sơ nhân khẩu."));
        String email = BusinessInput.email(request.email());
        ensureUniqueEmail(email, id);
        validateBirthInfo(request.birthDate(), request.birthYear());

        applyRequest(resident, request, email);
        Resident saved = residents.save(resident);
        return toDetail(saved);
    }

    @Transactional
    public void delete(long id) {
        Resident resident = residents.findById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy hồ sơ nhân khẩu."));

        if (countRefs("SELECT COUNT(*) FROM memberships WHERE resident_id = ?", id) > 0
                || countRefs("SELECT COUNT(*) FROM users WHERE resident_id = ?", id) > 0
                || countRefs("SELECT COUNT(*) FROM vehicles v JOIN memberships m ON m.id = v.registered_by_membership_id WHERE m.resident_id = ?", id) > 0
                || countRefs("SELECT COUNT(*) FROM residence_events re JOIN memberships m ON m.id = re.membership_id WHERE m.resident_id = ?", id) > 0
                || countRefs("SELECT COUNT(*) FROM resident_requests WHERE resident_id = ?", id) > 0) {
            throw new ResponseStatusException(CONFLICT, "Không thể xóa nhân khẩu đang có dữ liệu tham chiếu (hộ gia đình, tài khoản, xe, biến động hoặc yêu cầu).");
        }
        residents.delete(resident);
    }

    private void ensureUniqueEmail(String email, Long excludingResidentId) {
        if (email == null) {
            return;
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        boolean conflict = residents.findRegistrationProfiles(normalized).stream()
                .anyMatch(profile -> excludingResidentId == null || !excludingResidentId.equals(profile.getId()));
        if (conflict) {
            throw new ResponseStatusException(CONFLICT, "Email đã tồn tại.");
        }
    }

    private void applyRequest(Resident resident, ResidentRequest request, String email) {
        resident.setFullName(BulkRows.field("fullName", () -> BusinessInput.name(request.fullName())));
        resident.setEmail(email);
        resident.setPhone(BulkRows.field("phone", () -> BusinessInput.phone(request.phone(), true)));
        resident.setGender(normalizeOptional(request.gender()));
        if (request.status() != null) {
            resident.setStatus(request.status());
        }

        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        LocalDate birthDate = request.birthDate();
        Short birthYear = request.birthYear();
        if (birthDate != null && birthYear == null) {
            birthYear = (short) birthDate.getYear();
        }
        resident.setBirthDate(birthDate);
        resident.setBirthYear(birthYear);
        if (birthDate != null) {
            resident.setAge((long) Period.between(birthDate, today).getYears());
        } else if (birthYear != null) {
            resident.setAge((long) (today.getYear() - birthYear));
        } else {
            resident.setAge(null);
        }
    }

    private void validateBirthInfo(LocalDate birthDate, Short birthYear) {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        if (birthDate != null && birthDate.getYear() < 1900) {
            throw new ResponseStatusException(BAD_REQUEST, "Ngày sinh phải từ năm 1900 trở đi.");
        }
        if (birthDate != null && birthDate.isAfter(today)) {
            throw new ResponseStatusException(BAD_REQUEST, "Ngày sinh không được ở tương lai.");
        }
        if (birthYear != null && birthYear > today.getYear()) {
            throw new ResponseStatusException(BAD_REQUEST, "Năm sinh không được lớn hơn năm hiện tại.");
        }
        if (birthDate != null && birthYear != null && birthDate.getYear() != birthYear) {
            throw new ResponseStatusException(BAD_REQUEST, "Năm sinh không khớp với ngày sinh.");
        }
    }

    private ResidentDetail toDetail(Resident resident) {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        return new ResidentDetail(
                resident.getId(),
                resident.getFullName(),
                resident.getEmail(),
                resident.getPhone(),
                resident.getAge(),
                resident.getBirthDate(),
                resident.getBirthYear(),
                resident.getGender(),
                resident.getStatus(),
                findActiveMemberships(resident.getId(), today)
        );
    }

    private List<ResidentMembershipSummary> findActiveMemberships(Long residentId, LocalDate today) {
        return jdbc.query(
                """
                SELECT m.id AS membership_id, h.id AS household_id, h.household_code,
                       a.id AS apartment_id, a.apartment_number,
                       m.relationship_to_head, m.is_head, m.start_date, m.end_date
                FROM memberships m
                JOIN households h ON h.id = m.household_id
                JOIN apartments a ON a.id = h.apartment_id
                WHERE m.resident_id = ?
                  AND h.start_date <= ? AND (h.end_date IS NULL OR h.end_date > ?)
                  AND m.start_date <= ? AND (m.end_date IS NULL OR m.end_date > ?)
                ORDER BY m.is_primary DESC, m.is_head DESC, m.start_date DESC, m.id DESC
                """,
                (rs, rowNum) -> new ResidentMembershipSummary(
                        rs.getLong("membership_id"),
                        rs.getLong("household_id"),
                        rs.getString("household_code"),
                        rs.getLong("apartment_id"),
                        rs.getString("apartment_number"),
                        rs.getString("relationship_to_head"),
                        rs.getBoolean("is_head"),
                        rs.getObject("start_date", LocalDate.class),
                        rs.getObject("end_date", LocalDate.class)
                ),
                residentId, today, today, today, today
        );
    }

    private long countRefs(String sql, Long id) {
        Long count = jdbc.queryForObject(sql, Long.class, id);
        return count == null ? 0L : count;
    }

    private String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private record ResidentWithMemberships(Resident resident, List<ResidentMembershipSummary> memberships) {}
}
