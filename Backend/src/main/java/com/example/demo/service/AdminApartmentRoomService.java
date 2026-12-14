package com.example.demo.service;

import com.example.demo.dto.Res02Dtos.ActiveResidentSummary;
import com.example.demo.dto.Res02Dtos.ActiveApartmentHousehold;
import com.example.demo.dto.Res02Dtos.ApartmentDetail;
import com.example.demo.dto.Res02Dtos.ApartmentPage;
import com.example.demo.dto.Res02Dtos.ApartmentRequest;
import com.example.demo.dto.Res02Dtos.ApartmentStatusTotals;
import com.example.demo.dto.Res02Dtos.ApartmentSummary;
import com.example.demo.dto.Res02Dtos.BatchApartmentStatusRequest;
import com.example.demo.dto.Res02Dtos.RoomDetail;
import com.example.demo.dto.Res02Dtos.RoomRequest;
import com.example.demo.entity.Apartment;
import com.example.demo.entity.ApartmentRoom;
import com.example.demo.enums.ApartmentStatus;
import com.example.demo.enums.ApartmentType;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.ApartmentRoomRepository;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.validation.BusinessInput;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.math.BigDecimal;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class AdminApartmentRoomService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final ApartmentRepository apartments;
    private final ApartmentRoomRepository rooms;
    private final HouseholdRepository households;
    private final JdbcTemplate jdbc;
    private final SystemResident systemResident;

    public AdminApartmentRoomService(ApartmentRepository apartments,
                                     ApartmentRoomRepository rooms, HouseholdRepository households,
                                     JdbcTemplate jdbc, SystemResident systemResident) {
        this.apartments = apartments;
        this.rooms = rooms;
        this.households = households;
        this.jdbc = jdbc;
        this.systemResident = systemResident;
    }

    @Transactional(readOnly = true)
    public ApartmentPage list(String query, ApartmentStatus status, Integer floor, ApartmentType type,
                              Double minArea, Double maxArea, int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(BAD_REQUEST, "Thông số phân trang không hợp lệ.");
        }
        if ((minArea != null && (!Double.isFinite(minArea) || minArea < 0))
                || (maxArea != null && (!Double.isFinite(maxArea) || maxArea < 0))
                || (minArea != null && maxArea != null && minArea > maxArea)) {
            throw new ResponseStatusException(BAD_REQUEST, "Khoảng diện tích không hợp lệ.");
        }
        String normalizedQuery = query == null ? null : query.trim().toLowerCase(Locale.ROOT);
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        long systemId = systemResident.idOrZero();

        List<Apartment> filtered = apartments.findAll().stream()
                .filter(a -> normalizedQuery == null || normalizedQuery.isEmpty()
                        || (a.getApartmentNumber() != null && a.getApartmentNumber().toLowerCase(Locale.ROOT).contains(normalizedQuery))
                        || (a.getRoomNumber() != null && a.getRoomNumber().toLowerCase(Locale.ROOT).contains(normalizedQuery)))
                .filter(a -> status == null || a.getStatus() == status)
                .filter(a -> floor == null || floor.equals(a.getFloor()))
                .filter(a -> type == null || a.getType() == type)
                .filter(a -> minArea == null || (a.getArea() != null && a.getArea() >= minArea))
                .filter(a -> maxArea == null || (a.getArea() != null && a.getArea() <= maxArea))
                .sorted((a, b) -> String.valueOf(a.getApartmentNumber()).compareToIgnoreCase(String.valueOf(b.getApartmentNumber())))
                .toList();

        int total = filtered.size();
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / size);
        int currentPage = Math.min(page, Math.max(0, totalPages - 1));
        int fromIndex = currentPage * size;
        int toIndex = Math.min(fromIndex + size, total);

        List<ApartmentSummary> items = filtered.subList(fromIndex, toIndex).stream()
                .map(a -> {
                    long roomCount = rooms.findByApartmentIdOrderByRoomCode(a.getId()).size();
                    long activeResCount = countActiveResidents(a.getId(), today, systemId);
                    return new ApartmentSummary(
                            a.getId(),
                            a.getApartmentNumber(),
                            a.getRoomNumber(),
                            a.getFloor(),
                            a.getArea(),
                            a.getStatus(),
                            a.getType(),
                            roomCount,
                            activeResCount
                    );
                })
                .toList();

        var totals = new ApartmentStatusTotals(
                filtered.stream().filter(a -> a.getStatus() == ApartmentStatus.VACANT).count(),
                filtered.stream().filter(a -> a.getStatus() == ApartmentStatus.OCCUPIED).count(),
                filtered.stream().filter(a -> a.getStatus() == ApartmentStatus.RENT).count());
        return new ApartmentPage(items, currentPage, totalPages, total, totals);
    }

    @Transactional(readOnly = true)
    public ApartmentDetail get(long id) {
        Apartment apartment = apartments.findById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy căn hộ."));
        return toDetail(apartment);
    }

    @Transactional
    public ApartmentDetail create(ApartmentRequest request) {
        return toDetail(apartments.save(newApartment(request)));
    }

    private Apartment newApartment(ApartmentRequest request) {
        String aptNum = BulkRows.field("apartmentNumber", () -> apartmentCode(request.apartmentNumber()));
        int roomCount = BulkRows.field("roomNumber", () -> BusinessInput.roomCount(request.roomNumber()));
        if (apartments.findByApartmentNumber(aptNum) != null) {
            throw BulkRows.error(CONFLICT, "apartmentNumber", "Mã căn hộ đã tồn tại.");
        }
        Apartment apartment = new Apartment();
        apartment.setApartmentNumber(aptNum);
        apartment.setRoomNumber(Integer.toString(roomCount));
        apartment.setFloor(request.floor().intValueExact());
        apartment.setArea(BulkRows.field("area", () -> BusinessInput.area(request.area())).doubleValue());
        apartment.setStatus(request.status());
        apartment.setType(request.type());
        return apartment;
    }

    @Transactional
    public int createMany(List<ApartmentRequest> requests, boolean preview) {
        var seen = new java.util.HashSet<String>();
        var prepared = BulkRows.prepare(requests, request -> {
            var apartment = newApartment(request);
            BulkRows.unique(seen, apartment.getApartmentNumber(), "apartmentNumber", "Mã căn hộ trùng trong lô.");
            return apartment;
        });
        if (!preview) BulkRows.persist(prepared, apartments::saveAndFlush);
        return prepared.size();
    }

    @Transactional
    public ApartmentDetail update(long id, ApartmentRequest request) {
        Apartment apartment = lockApartment(id);
        String aptNum = apartment.getApartmentNumber().equals(request.apartmentNumber())
                ? apartment.getApartmentNumber() : apartmentCode(request.apartmentNumber());
        int roomCount = BusinessInput.roomCount(request.roomNumber());
        BigDecimal area = BusinessInput.area(request.area());
        var currentRooms = rooms.findByApartmentIdOrderByRoomCode(id);
        checkCapacity(roomCount, area, currentRooms.size(), knownArea(currentRooms));
        Apartment existing = apartments.findByApartmentNumber(aptNum);
        if (existing != null && !existing.getId().equals(id)) {
            throw new ResponseStatusException(CONFLICT, "Mã căn hộ đã tồn tại.");
        }

        checkVacantStatus(apartment, request.status(), LocalDate.now(BUSINESS_ZONE));
        if (!apartment.getApartmentNumber().equalsIgnoreCase(aptNum)
                && (hasReference("SELECT EXISTS(SELECT 1 FROM resident_apartment_numbers WHERE apartment_number = ?)",
                        apartment.getApartmentNumber())
                || hasReference("SELECT EXISTS(SELECT 1 FROM bills WHERE apartment_number = ? AND household_id IS NULL)",
                        apartment.getApartmentNumber()))) {
            throw new ResponseStatusException(CONFLICT, "Không thể đổi mã căn hộ đang được hồ sơ hoặc khoản thu cũ tham chiếu.");
        }

        apartment.setApartmentNumber(aptNum);
        apartment.setRoomNumber(Integer.toString(roomCount));
        apartment.setFloor(request.floor().intValueExact());
        apartment.setArea(area.doubleValue());
        apartment.setStatus(request.status());
        apartment.setType(request.type());
        Apartment saved = apartments.save(apartment);
        return toDetail(saved);
    }

    @Transactional
    public int updateStatuses(BatchApartmentStatusRequest request) {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        List<Apartment> targets = request.ids().stream().distinct().sorted().map(this::lockApartment).toList();
        targets.forEach(apartment -> checkVacantStatus(apartment, request.status(), today));
        targets.forEach(apartment -> apartment.setStatus(request.status()));
        return targets.size();
    }

    private void checkVacantStatus(Apartment apartment, ApartmentStatus status, LocalDate today) {
        if (status == ApartmentStatus.VACANT && households.hasEffectiveHousehold(apartment.getId(), today)) {
            throw new ResponseStatusException(CONFLICT, "Không thể chuyển căn hộ " + apartment.getApartmentNumber()
                    + " sang trạng thái trống khi đang có hộ gia đình.");
        }
    }

    @Transactional
    public void delete(long id) {
        Apartment apartment = lockApartment(id);
        List<String> reasons = deletionReasons(apartment);
        if (!reasons.isEmpty()) {
            throw new ResponseStatusException(CONFLICT, String.join(" ", reasons));
        }
        jdbc.update("DELETE FROM apartments WHERE id = ?", id);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public int deleteBatch(List<Long> ids) {
        var targets = new java.util.ArrayList<Apartment>();
        var blocked = new java.util.ArrayList<String>();
        for (Long id : ids.stream().distinct().sorted().toList()) {
            var apartment = apartments.findLockedById(id);
            if (apartment.isEmpty()) {
                blocked.add("Căn hộ #" + id + " không còn tồn tại.");
                continue;
            }
            var target = apartment.get();
            var reasons = deletionReasons(target);
            if (!reasons.isEmpty()) {
                blocked.add(target.getApartmentNumber() + " · " + String.join(" ", reasons));
            }
            targets.add(target);
        }
        if (!blocked.isEmpty()) {
            var error = new ResponseStatusException(CONFLICT, String.join(" | ", blocked));
            error.getBody().setProperty("blocked", blocked);
            throw error;
        }
        targets.forEach(target -> jdbc.update("DELETE FROM apartments WHERE id = ?", target.getId()));
        return targets.size();
    }

    private List<String> deletionReasons(Apartment apartment) {
        Long id = apartment.getId();
        var reasons = new java.util.ArrayList<String>();
        if (rooms.existsByApartmentId(id)) {
            reasons.add("Không thể xóa căn hộ đang có phòng.");
        }
        if (hasReference("SELECT EXISTS(SELECT 1 FROM households WHERE apartment_id = ?)", id)) {
            reasons.add("Không thể xóa căn hộ có hộ gia đình hiện tại hoặc lịch sử cư trú.");
        }
        if (hasReference("SELECT EXISTS(SELECT 1 FROM invoices WHERE apartment_id = ?)", id)
                || hasReference("SELECT EXISTS(SELECT 1 FROM apartment_bills WHERE apartment_id = ?)", id)
                || hasReference("SELECT EXISTS(SELECT 1 FROM bills WHERE apartment_number = ?)", apartment.getApartmentNumber())) {
            reasons.add("Không thể xóa căn hộ có lịch sử khoản thu hoặc hóa đơn.");
        }
        if (hasReference("SELECT EXISTS(SELECT 1 FROM resident_requests WHERE apartment_id = ?)", id)) {
            reasons.add("Không thể xóa căn hộ có yêu cầu của cư dân.");
        }
        if (hasLegacyResidenceLinks(apartment)) {
            reasons.add("Không thể xóa căn hộ còn liên kết cư dân từ dữ liệu cũ.");
        }
        return reasons;
    }

    @Transactional
    public ApartmentDetail addRoom(long apartmentId, RoomRequest request) {
        Apartment apartment = lockApartment(apartmentId);
        var room = newRoom(apartmentId, request);
        checkRoomWrite(apartment, null, room.getAreaM2());
        rooms.save(room);
        return toDetail(apartment);
    }

    private ApartmentRoom newRoom(long apartmentId, RoomRequest request) {
        String code = BulkRows.field("roomCode", () -> roomCode(request.roomCode()));
        BigDecimal area = BulkRows.field("areaM2", () -> BusinessInput.area(request.areaM2()));
        if (rooms.existsByApartmentIdAndRoomCodeIgnoreCase(apartmentId, code))
            throw BulkRows.error(CONFLICT, "roomCode", "Mã phòng đã tồn tại trong căn hộ này.");
        ApartmentRoom room = new ApartmentRoom();
        room.setApartmentId(apartmentId);
        room.setRoomCode(code);
        room.setKind(request.kind().trim());
        room.setAreaM2(area);
        return room;
    }

    @Transactional
    public int addRooms(long id, List<RoomRequest> requests, boolean preview) {
        var apartment = lockApartment(id);
        var seen = new java.util.HashSet<String>();
        var prepared = BulkRows.prepare(requests, request -> {
            var room = newRoom(id, request);
            BulkRows.unique(seen, room.getRoomCode(), "roomCode", "Mã phòng trùng trong lô.");
            return room;
        });
        var current = rooms.findByApartmentIdOrderByRoomCode(id);
        int declared = BusinessInput.roomCount(apartment.getRoomNumber());
        var capacity = apartment.getArea() == null ? null : BigDecimal.valueOf(apartment.getArea());
        checkCapacity(declared, capacity, current.size() + prepared.size(), knownArea(current).add(knownArea(prepared)));
        if (!preview) BulkRows.persist(prepared, rooms::saveAndFlush);
        return prepared.size();
    }

    @Transactional
    public ApartmentDetail updateRoom(long apartmentId, long roomId, RoomRequest request) {
        Apartment apartment = lockApartment(apartmentId);
        ApartmentRoom room = rooms.findById(roomId)
                .filter(r -> r.getApartmentId().equals(apartmentId))
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy phòng thuộc căn hộ này."));
        String code = room.getRoomCode().equals(request.roomCode()) ? room.getRoomCode() : roomCode(request.roomCode());
        BigDecimal area = BusinessInput.area(request.areaM2());
        checkRoomWrite(apartment, roomId, area);
        if (rooms.existsByApartmentIdAndRoomCodeIgnoreCaseAndIdNot(apartmentId, code, roomId)) {
            throw new ResponseStatusException(CONFLICT, "Mã phòng đã tồn tại trong căn hộ này.");
        }
        room.setRoomCode(code);
        room.setKind(request.kind().trim());
        room.setAreaM2(area);
        rooms.save(room);
        return toDetail(apartment);
    }

    @Transactional
    public ApartmentDetail deleteRoom(long apartmentId, long roomId) {
        Apartment apartment = lockApartment(apartmentId);
        ApartmentRoom room = rooms.findById(roomId)
                .filter(r -> r.getApartmentId().equals(apartmentId))
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy phòng thuộc căn hộ này."));
        rooms.delete(room);
        return toDetail(apartment);
    }

    private ApartmentDetail toDetail(Apartment apartment) {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        List<RoomDetail> roomDetails = rooms.findByApartmentIdOrderByRoomCode(apartment.getId()).stream()
                .map(r -> new RoomDetail(r.getId(), r.getApartmentId(), r.getRoomCode(), r.getKind(), r.getAreaM2()))
                .toList();

        List<ActiveResidentSummary> activeResidents = jdbc.query(
                """
                SELECT r.id AS resident_id, r.full_name, h.id AS household_id, h.household_code,
                       m.relationship_to_head, m.is_head
                FROM memberships m
                JOIN households h ON h.id = m.household_id
                JOIN residents r ON r.id = m.resident_id
                WHERE h.apartment_id = ?
                  AND h.start_date <= ? AND (h.end_date IS NULL OR h.end_date > ?)
                  AND m.start_date <= ? AND (m.end_date IS NULL OR m.end_date > ?) AND m.resident_id <> ?
                ORDER BY m.is_head DESC, r.full_name ASC
                """,
                (rs, rowNum) -> new ActiveResidentSummary(
                        rs.getLong("resident_id"),
                        rs.getString("full_name"),
                        rs.getLong("household_id"),
                        rs.getString("household_code"),
                        rs.getString("relationship_to_head"),
                        rs.getBoolean("is_head")
                ),
                apartment.getId(), today, today, today, today, systemResident.idOrZero()
        );

        BigDecimal areaUsed = roomDetails.stream().map(RoomDetail::areaM2)
                .filter(java.util.Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new ApartmentDetail(
                apartment.getId(),
                apartment.getApartmentNumber(),
                apartment.getRoomNumber(),
                apartment.getFloor(),
                apartment.getArea(),
                apartment.getStatus(),
                apartment.getType(),
                roomDetails,
                jdbc.query("""
                        SELECT id, household_code FROM households
                        WHERE apartment_id = ? AND start_date <= ? AND (end_date IS NULL OR end_date > ?)
                        ORDER BY household_code
                        """, (rs, row) -> new ActiveApartmentHousehold(rs.getLong("id"), rs.getString("household_code")),
                        apartment.getId(), today, today),
                activeResidents,
                hasLegacyResidenceLinks(apartment),
                areaUsed,
                apartment.getArea() == null ? null : BigDecimal.valueOf(apartment.getArea()).subtract(areaUsed),
                roomDetails.stream().filter(room -> room.areaM2() == null).count()
        );
    }

    private void checkRoomWrite(Apartment apartment, Long roomId, BigDecimal area) {
        var otherRooms = rooms.findByApartmentIdOrderByRoomCode(apartment.getId()).stream()
                .filter(room -> !room.getId().equals(roomId)).toList();
        BigDecimal total = knownArea(otherRooms);
        if (area != null) total = total.add(area);
        checkCapacity(BusinessInput.roomCount(apartment.getRoomNumber()),
                apartment.getArea() == null ? null : BigDecimal.valueOf(apartment.getArea()), otherRooms.size() + 1, total);
    }

    private static BigDecimal knownArea(List<ApartmentRoom> entries) {
        return entries.stream().map(ApartmentRoom::getAreaM2).filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static void checkCapacity(int declared, BigDecimal area, int used, BigDecimal known) {
        if (used > declared) {
            throw new ResponseStatusException(CONFLICT, "Số phòng con vượt số phòng khai báo của căn hộ.");
        }
        if (known.signum() > 0 && area == null) {
            throw new ResponseStatusException(CONFLICT, "Cần khai báo diện tích căn hộ trước khi nhập diện tích phòng.");
        }
        if (area != null && known.compareTo(area) > 0) {
            throw new ResponseStatusException(CONFLICT, "Tổng diện tích phòng đã khai báo vượt diện tích căn hộ.");
        }
    }

    private static String apartmentCode(String raw) {
        return BusinessInput.code(raw, BusinessInput.APARTMENT_CODE, 50, "Mã căn hộ chỉ gồm chữ, số và dấu gạch ngang phân cách, tối đa 50 ký tự.");
    }

    private static String roomCode(String raw) {
        return BusinessInput.code(raw, BusinessInput.ROOM_CODE, 32,
                "Mã phòng chỉ gồm chữ, số và dấu gạch phân cách, tối đa 32 ký tự.");
    }

    private long countActiveResidents(Long apartmentId, LocalDate today, long systemId) {
        Long count = jdbc.queryForObject(
                """
                SELECT COUNT(DISTINCT m.resident_id)
                FROM memberships m
                JOIN households h ON h.id = m.household_id
                WHERE h.apartment_id = ?
                  AND h.start_date <= ? AND (h.end_date IS NULL OR h.end_date > ?)
                  AND m.start_date <= ? AND (m.end_date IS NULL OR m.end_date > ?) AND m.resident_id <> ?
                """,
                Long.class,
                apartmentId, today, today, today, today, systemId
        );
        return count == null ? 0L : count;
    }

    private Apartment lockApartment(long id) {
        return apartments.findLockedById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy căn hộ."));
    }

    private boolean hasReference(String sql, Object key) {
        return Boolean.TRUE.equals(jdbc.queryForObject(sql, Boolean.class, key));
    }

    private boolean hasLegacyResidenceLinks(Apartment apartment) {
        return hasReference("SELECT EXISTS(SELECT 1 FROM apartment_residents WHERE apartment_id = ?)", apartment.getId())
                || hasReference("SELECT EXISTS(SELECT 1 FROM resident_apartment_numbers WHERE apartment_number = ?)",
                        apartment.getApartmentNumber());
    }
}
