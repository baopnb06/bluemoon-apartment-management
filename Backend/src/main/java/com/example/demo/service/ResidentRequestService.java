package com.example.demo.service;

import com.example.demo.dto.Res04Dtos.CreateResidentRequestDto;
import com.example.demo.dto.Res04Dtos.PageResult;
import com.example.demo.dto.Res04Dtos.ResidentRequestDetail;
import com.example.demo.dto.Res04Dtos.ReviewResidentRequestDto;
import com.example.demo.entity.Resident;
import com.example.demo.entity.ResidentRequest;
import com.example.demo.entity.User;
import com.example.demo.enums.ResidentRequestStatus;
import com.example.demo.enums.ResidentRequestType;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.ResidentRequestRepository;
import com.example.demo.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.Locale;
import java.util.UUID;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class ResidentRequestService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final ResidentRequestRepository requests;
    private final ResidentRepository residents;
    private final UserRepository users;
    private final JdbcTemplate jdbc;
    private final EntityManager em;

    public ResidentRequestService(ResidentRequestRepository requests,
                                  ResidentRepository residents,
                                  UserRepository users,
                                  JdbcTemplate jdbc,
                                  EntityManager em) {
        this.requests = requests;
        this.residents = residents;
        this.users = users;
        this.jdbc = jdbc;
        this.em = em;
    }

    @Transactional(readOnly = true)
    public PageResult<ResidentRequestDetail> myRequests(String username, ResidentRequestStatus status, int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(BAD_REQUEST, "Thông số phân trang không hợp lệ.");
        }
        Long residentId = requireResidentId(username);
        List<ResidentRequestDetail> filtered = requests.findByResidentIdOrderByCreatedAtDescIdDesc(residentId).stream()
                .filter(r -> status == null || status == r.getStatus())
                .map(this::toDetail)
                .toList();
        return paginate(filtered, page, size);
    }

    @Transactional(readOnly = true)
    public ResidentRequestDetail getMyRequest(String username, long id) {
        Long residentId = requireResidentId(username);
        ResidentRequest req = requests.findById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy yêu cầu."));
        if (!residentId.equals(req.getResidentId())) {
            throw new ResponseStatusException(FORBIDDEN, "Bạn không có quyền xem yêu cầu của cư dân khác.");
        }
        return toDetail(req);
    }

    public record Submission(ResidentRequestDetail request, boolean created) {}

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Submission create(String username, CreateResidentRequestDto dto, UUID idempotencyKey) {
        Long residentId = requireResidentId(username);
        String subject = dto.subject().trim();
        String content = checkedText(dto.content(), "Nội dung");
        JsonNode proposedChange = normalizeProposedChange(dto);
        String requestKey = idempotencyKey == null
                ? "REQ-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase(Locale.ROOT)
                : "REQ-" + residentId + "-" + idempotencyKey;
        if (idempotencyKey != null) {
            // Serialize submissions for this resident before checking the database's unique request key.
            if (em.find(Resident.class, residentId, LockModeType.PESSIMISTIC_WRITE) == null) {
                throw new ResponseStatusException(FORBIDDEN, "Không tìm thấy hồ sơ cư dân của tài khoản.");
            }
            var previous = requests.findByRequestKeyAndResidentId(requestKey, residentId).orElse(null);
            if (previous != null) {
                if (previous.getRequestType() != dto.requestType() || !subject.equals(previous.getSubject())
                        || !content.equals(previous.getContent()) || !Objects.equals(proposedChange, previous.getProposedChange())) {
                    throw new ResponseStatusException(CONFLICT, "Khóa gửi đã được dùng cho yêu cầu có nội dung khác.");
                }
                return new Submission(toDetail(previous), false);
            }
        }
        LocalDate today = LocalDate.now(BUSINESS_ZONE);

        var activePlacement = jdbc.query(
                """
                SELECT h.id AS household_id, h.apartment_id
                FROM memberships m
                JOIN households h ON h.id = m.household_id
                WHERE m.resident_id = ?
                  AND h.start_date <= ? AND (h.end_date IS NULL OR h.end_date > ?)
                  AND m.start_date <= ? AND (m.end_date IS NULL OR m.end_date > ?)
                ORDER BY m.is_primary DESC, m.start_date DESC
                LIMIT 1
                """,
                (rs, rowNum) -> new long[] { rs.getLong("household_id"), rs.getLong("apartment_id") },
                residentId, today, today, today, today
        );

        ResidentRequest req = new ResidentRequest();
        req.setRequestKey(requestKey);
        req.setResidentId(residentId);
        if (!activePlacement.isEmpty()) {
            req.setHouseholdId(activePlacement.get(0)[0]);
            req.setApartmentId(activePlacement.get(0)[1]);
        }
        req.setRequestType(dto.requestType());
        req.setSubject(subject);
        req.setContent(content);
        req.setProposedChange(proposedChange);
        req.setStatus(ResidentRequestStatus.PENDING);
        req.setCreatedAt(LocalDateTime.now(BUSINESS_ZONE));

        return new Submission(toDetail(requests.save(req)), true);
    }

    private static JsonNode normalizeProposedChange(CreateResidentRequestDto request) {
        JsonNode change = request.proposedChange();
        if (change == null || change.isNull()) return null;
        if (request.requestType() != ResidentRequestType.UPDATE_INFO || !change.isObject()) {
            throw new ResponseStatusException(BAD_REQUEST,
                    "Thông tin đề nghị cập nhật phải là một đối tượng và chỉ áp dụng cho yêu cầu cập nhật thông tin.");
        }
        return change;
    }

    private static String checkedText(String text, String label) {
        String value = text.trim();
        if (value.getBytes(UTF_8).length > 65_535) {
            throw new ResponseStatusException(BAD_REQUEST, label + " vượt quá dung lượng cho phép. Vui lòng rút ngắn.");
        }
        return value;
    }

    @Transactional(readOnly = true)
    public PageResult<ResidentRequestDetail> adminList(ResidentRequestStatus status,
                                                       ResidentRequestType requestType,
                                                       String query,
                                                       int page,
                                                       int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(BAD_REQUEST, "Thông số phân trang không hợp lệ.");
        }
        String q = query == null ? null : query.trim().toLowerCase(Locale.ROOT);
        List<ResidentRequestDetail> filtered = requests.findAll().stream()
                .filter(r -> status == null || status == r.getStatus())
                .filter(r -> requestType == null || requestType == r.getRequestType())
                .map(this::toDetail)
                .filter(d -> q == null || q.isEmpty()
                        || (d.subject() != null && d.subject().toLowerCase(Locale.ROOT).contains(q))
                        || (d.residentName() != null && d.residentName().toLowerCase(Locale.ROOT).contains(q))
                        || (d.requestKey() != null && d.requestKey().toLowerCase(Locale.ROOT).contains(q)))
                .sorted((a, b) -> b.createdAt().compareTo(a.createdAt()))
                .toList();
        return paginate(filtered, page, size);
    }

    @Transactional
    public ResidentRequestDetail review(long id, ReviewResidentRequestDto dto, String adminUsername) {
        if (dto.status() == ResidentRequestStatus.PENDING) {
            throw new ResponseStatusException(BAD_REQUEST, "Trạng thái xử lý không hợp lệ.");
        }
        ResidentRequest req = em.find(ResidentRequest.class, id, LockModeType.PESSIMISTIC_WRITE);
        if (req == null) {
            throw new ResponseStatusException(NOT_FOUND, "Không tìm thấy yêu cầu.");
        }
        if (req.getStatus() != ResidentRequestStatus.PENDING) {
            throw new ResponseStatusException(CONFLICT, "Yêu cầu này đã được xử lý trước đó.");
        }

        boolean updatesProfile = req.getRequestType() == ResidentRequestType.UPDATE_INFO;
        if ((updatesProfile && dto.status() == ResidentRequestStatus.RESOLVED)
                || (!updatesProfile && dto.status() == ResidentRequestStatus.APPROVED)) {
            throw new ResponseStatusException(BAD_REQUEST, "Kết quả xử lý không phù hợp với loại yêu cầu.");
        }
        String response = dto.response() == null ? null : checkedText(dto.response(), "Phản hồi");
        if (updatesProfile && dto.status() == ResidentRequestStatus.APPROVED) {
            applyWhitelistedResidentUpdate(req.getResidentId(), req.getProposedChange());
        }

        User admin = adminUsername == null ? null : users.findByName(adminUsername);
        req.setStatus(dto.status());
        req.setReviewedByUserId(admin == null ? null : admin.getId());
        req.setReviewedAt(LocalDateTime.now(BUSINESS_ZONE));
        req.setResponse(response);

        return toDetail(requests.save(req));
    }

    private void applyWhitelistedResidentUpdate(Long residentId, JsonNode proposedChange) {
        if (proposedChange == null || !proposedChange.isObject()) {
            return;
        }
        Resident resident = residents.findById(residentId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy hồ sơ cư dân."));

        if (proposedChange.hasNonNull("fullName")) {
            String fullName = proposedChange.get("fullName").asText().trim();
            if (!fullName.isEmpty()) {
                resident.setFullName(fullName);
            }
        }
        if (proposedChange.hasNonNull("phone")) {
            resident.setPhone(proposedChange.get("phone").asText().trim());
        }
        if (proposedChange.hasNonNull("email")) {
            String email = proposedChange.get("email").asText().trim();
            if (!email.isEmpty()) {
                String normalized = email.toLowerCase(java.util.Locale.ROOT);
                boolean conflict = residents.findRegistrationProfiles(normalized).stream()
                        .anyMatch(profile -> !residentId.equals(profile.getId()));
                if (conflict) {
                    throw new ResponseStatusException(CONFLICT, "Email mới đã được sử dụng bởi cư dân khác.");
                }
                resident.setEmail(email);
            }
        }
        if (proposedChange.hasNonNull("gender")) {
            resident.setGender(proposedChange.get("gender").asText().trim());
        }
        if (proposedChange.hasNonNull("birthDate")) {
            LocalDate bd = LocalDate.parse(proposedChange.get("birthDate").asText().trim());
            resident.setBirthDate(bd);
            resident.setBirthYear((short) bd.getYear());
        } else if (proposedChange.hasNonNull("birthYear")) {
            resident.setBirthYear((short) proposedChange.get("birthYear").asInt());
        }
        residents.save(resident);
    }

    private Long requireResidentId(String username) {
        User user = username == null ? null : users.findByName(username);
        if (user == null || user.getResidentId() == null) {
            throw new ResponseStatusException(FORBIDDEN, "Tài khoản chưa được liên kết với hồ sơ cư dân.");
        }
        return user.getResidentId();
    }

    private ResidentRequestDetail toDetail(ResidentRequest r) {
        String residentName = residents.findById(r.getResidentId()).map(Resident::getFullName).orElse(null);
        return new ResidentRequestDetail(
                r.getId(),
                r.getRequestKey(),
                r.getResidentId(),
                residentName,
                r.getHouseholdId(),
                r.getApartmentId(),
                r.getRequestType(),
                r.getSubject(),
                r.getContent(),
                r.getProposedChange(),
                r.getStatus(),
                r.getCreatedAt(),
                r.getReviewedByUserId(),
                r.getReviewedAt(),
                r.getResponse()
        );
    }

    private PageResult<ResidentRequestDetail> paginate(List<ResidentRequestDetail> list, int page, int size) {
        int total = list.size();
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / size);
        int fromIdx = (int) Math.min((long) page * size, total);
        int toIdx = (int) Math.min((long) fromIdx + size, total);
        return new PageResult<>(list.subList(fromIdx, toIdx), page, totalPages, total);
    }
}
