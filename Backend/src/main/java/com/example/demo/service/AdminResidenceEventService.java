package com.example.demo.service;

import com.example.demo.dto.Res03Dtos.PageResult;
import com.example.demo.dto.Res03Dtos.RecordResidenceEventRequest;
import com.example.demo.dto.Res03Dtos.ResidenceEventDetail;
import com.example.demo.entity.Membership;
import com.example.demo.entity.ResidenceEvent;
import com.example.demo.enums.ResidenceEventType;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.repository.MembershipRepository;
import com.example.demo.repository.ResidenceEventRepository;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.repository.VehicleRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class AdminResidenceEventService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final ResidenceEventRepository events;
    private final MembershipRepository memberships;
    private final HouseholdRepository households;
    private final ResidentRepository residents;
    private final VehicleRepository vehicles;
    private final UserRepository users;
    private final JdbcTemplate jdbc;
    private final SystemResident systemResident;

    public AdminResidenceEventService(ResidenceEventRepository events,
                                      MembershipRepository memberships,
                                      HouseholdRepository households,
                                      ResidentRepository residents,
                                      VehicleRepository vehicles,
                                      UserRepository users,
                                      JdbcTemplate jdbc, SystemResident systemResident) {
        this.events = events;
        this.memberships = memberships;
        this.households = households;
        this.residents = residents;
        this.vehicles = vehicles;
        this.users = users;
        this.jdbc = jdbc;
        this.systemResident = systemResident;
    }

    @Transactional(readOnly = true)
    public PageResult<ResidenceEventDetail> list(String query,
                                                 Long householdId,
                                                 Long residentId,
                                                 ResidenceEventType eventType,
                                                 LocalDate fromDate,
                                                 LocalDate toDate,
                                                 int page,
                                                 int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(BAD_REQUEST, "Thông số phân trang không hợp lệ.");
        }
        String q = query == null ? null : query.trim().toLowerCase(Locale.ROOT);

        List<ResidenceEventDetail> all = jdbc.query(
                """
                SELECT e.id, e.membership_id, h.id AS household_id, h.household_code,
                       r.id AS resident_id, r.full_name AS resident_name,
                       e.event_type, e.effective_from, e.effective_to,
                       e.note, e.reason, e.destination, e.recorded_by_user_id, e.recorded_at
                FROM residence_events e
                JOIN memberships m ON m.id = e.membership_id
                JOIN households h ON h.id = m.household_id
                JOIN residents r ON r.id = m.resident_id
                ORDER BY e.recorded_at DESC, e.id DESC
                """,
                (rs, rowNum) -> new ResidenceEventDetail(
                        rs.getLong("id"),
                        rs.getLong("membership_id"),
                        rs.getLong("household_id"),
                        rs.getString("household_code"),
                        rs.getLong("resident_id"),
                        rs.getString("resident_name"),
                        ResidenceEventType.valueOf(rs.getString("event_type")),
                        rs.getObject("effective_from", LocalDate.class),
                        rs.getObject("effective_to", LocalDate.class),
                        rs.getString("note"),
                        rs.getString("reason"),
                        rs.getString("destination"),
                        rs.getObject("recorded_by_user_id", Long.class),
                        rs.getObject("recorded_at", LocalDateTime.class)
                )
        );

        List<ResidenceEventDetail> filtered = all.stream()
                .filter(e -> householdId == null || householdId.equals(e.householdId()))
                .filter(e -> residentId == null || residentId.equals(e.residentId()))
                .filter(e -> eventType == null || eventType == e.eventType())
                .filter(e -> fromDate == null || !e.effectiveFrom().isBefore(fromDate))
                .filter(e -> toDate == null || !e.effectiveFrom().isAfter(toDate))
                .filter(e -> q == null || q.isEmpty()
                        || (e.residentName() != null && e.residentName().toLowerCase(Locale.ROOT).contains(q))
                        || (e.householdCode() != null && e.householdCode().toLowerCase(Locale.ROOT).contains(q))
                        || (e.reason() != null && e.reason().toLowerCase(Locale.ROOT).contains(q))
                        || (e.destination() != null && e.destination().toLowerCase(Locale.ROOT).contains(q)))
                .toList();

        int total = filtered.size();
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / size);
        int fromIdx = Math.min(page * size, total);
        int toIdx = Math.min(fromIdx + size, total);

        return new PageResult<>(filtered.subList(fromIdx, toIdx), page, totalPages, total);
    }

    @Transactional(readOnly = true)
    public ResidenceEventDetail get(long id) {
        return list(null, null, null, null, null, null, 0, 100).items().stream()
                .filter(e -> e.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy biến động cư trú."));
    }

    @Transactional
    public ResidenceEventDetail record(RecordResidenceEventRequest request, String actorUsername) {
        Membership initial = memberships.findById(request.membershipId())
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy tư cách thành viên."));
        households.findLockedById(initial.getHouseholdId())
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy hộ gia đình."));
        residents.findLockedByIdInOrdered(List.of(initial.getResidentId()));
        systemResident.requireResident(initial.getResidentId());
        Membership membership = memberships.findById(request.membershipId())
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy tư cách thành viên."));

        LocalDate from = request.effectiveFrom();
        LocalDate to = request.effectiveTo();
        if (to != null && !to.isAfter(from)) {
            throw new ResponseStatusException(BAD_REQUEST, "Ngày kết thúc hiệu lực phải sau ngày bắt đầu.");
        }
        if ((request.eventType() == ResidenceEventType.TEMPORARY_STAY
                || request.eventType() == ResidenceEventType.TEMPORARY_ABSENCE) && to == null) {
            throw new ResponseStatusException(BAD_REQUEST, "Biến động tạm trú/tạm vắng bắt buộc phải có ngày kết thúc.");
        }

        if (from.isBefore(membership.getStartDate())
                || (membership.getEndDate() != null && !from.isBefore(membership.getEndDate()))) {
            throw new ResponseStatusException(CONFLICT, "Ngày hiệu lực biến động nằm ngoài khoảng thời gian hiệu lực của thành viên.");
        }
        if (to != null && membership.getEndDate() != null && to.isAfter(membership.getEndDate())) {
            throw new ResponseStatusException(CONFLICT, "Ngày kết thúc biến động vượt quá khoảng thời gian hiệu lực của thành viên.");
        }

        if (request.eventType() == ResidenceEventType.MOVE_OUT || request.eventType() == ResidenceEventType.DEATH) {
            if (!from.isAfter(membership.getStartDate())) {
                throw new ResponseStatusException(BAD_REQUEST, "Ngày chuyển đi/từ trần phải sau ngày bắt đầu tư cách thành viên.");
            }
            if (membership.isHead()) {
                Long otherActive = jdbc.queryForObject(
                        """
                        SELECT COUNT(*) FROM memberships
                        WHERE household_id = ? AND id <> ?
                          AND start_date <= ? AND (end_date IS NULL OR end_date > ?)
                        """,
                        Long.class,
                        membership.getHouseholdId(), membership.getId(), from, from
                );
                if (otherActive != null && otherActive > 0) {
                    throw new ResponseStatusException(CONFLICT, "Không thể kết thúc chủ hộ khi hộ vẫn còn thành viên khác; vui lòng chuyển chủ hộ trước.");
                }
            }
            if (!vehicles.lockConflictingForMembership(membership.getId(), membership.getStartDate(), from).isEmpty()) {
                throw new ResponseStatusException(CONFLICT, "Không thể ghi nhận biến động kết thúc thành viên vì còn phương tiện đứng tên vượt quá ngày hiệu lực.");
            }
            if (!events.lockConflictingForMembership(membership.getId(), membership.getStartDate(), from).isEmpty()) {
                throw new ResponseStatusException(CONFLICT, "Không thể ghi nhận biến động kết thúc thành viên vì còn biến động cư trú khác vượt quá ngày hiệu lực.");
            }
            membership.setEndDate(from);
            memberships.save(membership);
        } else if (request.eventType() == ResidenceEventType.RELATIONSHIP_CHANGE) {
            String newRel = request.newRelationshipToHead() == null ? null : request.newRelationshipToHead().trim();
            if (newRel == null || newRel.isEmpty()) {
                throw new ResponseStatusException(BAD_REQUEST, "Cần cung cấp quan hệ mới khi ghi nhận thay đổi quan hệ.");
            }
            if (membership.isHead()) {
                throw new ResponseStatusException(CONFLICT, "Không thể đổi quan hệ của chủ hộ; vui lòng dùng chức năng chuyển chủ hộ.");
            }
            membership.setRelationshipToHead(newRel);
            memberships.save(membership);
        }
        // TEMPORARY_ABSENCE / TEMPORARY_STAY: giữ nguyên is_primary và membership

        var actorUser = actorUsername == null ? null : users.findByName(actorUsername);
        Long recordedByUserId = actorUser == null ? null : actorUser.getId();

        ResidenceEvent event = new ResidenceEvent();
        event.setMembershipId(membership.getId());
        event.setRecordedByUserId(recordedByUserId);
        event.setEventType(request.eventType());
        event.setEffectiveFrom(from);
        event.setEffectiveTo(to);
        event.setNote(request.note());
        event.setReason(request.reason());
        event.setDestination(request.destination());
        event.setRecordedAt(LocalDateTime.now(BUSINESS_ZONE));

        ResidenceEvent saved = events.save(event);
        return get(saved.getId());
    }
}
