package com.example.demo.service;

import com.example.demo.dto.Res02Dtos.ActiveResidentSummary;
import com.example.demo.dto.Res02Dtos.ApartmentDetail;
import com.example.demo.dto.Res02Dtos.ApartmentRequest;
import com.example.demo.dto.Res02Dtos.ApartmentSummary;
import com.example.demo.dto.Res02Dtos.PageResult;
import com.example.demo.dto.Res02Dtos.RoomDetail;
import com.example.demo.dto.Res02Dtos.RoomRequest;
import com.example.demo.entity.Apartment;
import com.example.demo.entity.ApartmentRoom;
import com.example.demo.enums.ApartmentStatus;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.ApartmentRoomRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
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
    private final JdbcTemplate jdbc;

    public AdminApartmentRoomService(ApartmentRepository apartments,
                                     ApartmentRoomRepository rooms,
                                     JdbcTemplate jdbc) {
        this.apartments = apartments;
        this.rooms = rooms;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public PageResult<ApartmentSummary> list(String query, ApartmentStatus status, Integer floor, int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(BAD_REQUEST, "Thông số phân trang không hợp lệ.");
        }
        String normalizedQuery = query == null ? null : query.trim().toLowerCase(Locale.ROOT);
        LocalDate today = LocalDate.now(BUSINESS_ZONE);

        List<Apartment> filtered = apartments.findAll().stream()
                .filter(a -> normalizedQuery == null || normalizedQuery.isEmpty()
                        || (a.getApartmentNumber() != null && a.getApartmentNumber().toLowerCase(Locale.ROOT).contains(normalizedQuery))
                        || (a.getRoomNumber() != null && a.getRoomNumber().toLowerCase(Locale.ROOT).contains(normalizedQuery)))
                .filter(a -> status == null || a.getStatus() == status)
                .filter(a -> floor == null || floor.equals(a.getFloor()))
                .sorted((a, b) -> String.valueOf(a.getApartmentNumber()).compareToIgnoreCase(String.valueOf(b.getApartmentNumber())))
                .toList();

        int total = filtered.size();
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / size);
        int fromIndex = Math.min(page * size, total);
        int toIndex = Math.min(fromIndex + size, total);

        List<ApartmentSummary> items = filtered.subList(fromIndex, toIndex).stream()
                .map(a -> {
                    long roomCount = rooms.findByApartmentIdOrderByRoomCode(a.getId()).size();
                    long activeResCount = countActiveResidents(a.getId(), today);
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

        return new PageResult<>(items, page, totalPages, total);
    }

    @Transactional(readOnly = true)
    public ApartmentDetail get(long id) {
        Apartment apartment = apartments.findById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy căn hộ."));
        return toDetail(apartment);
    }

    @Transactional
    public ApartmentDetail create(ApartmentRequest request) {
        String aptNum = request.apartmentNumber().trim();
        if (apartments.findByApartmentNumber(aptNum) != null) {
            throw new ResponseStatusException(CONFLICT, "Mã căn hộ đã tồn tại.");
        }
        Apartment apartment = new Apartment();
        apartment.setApartmentNumber(aptNum);
        apartment.setRoomNumber(request.roomNumber().trim());
        apartment.setFloor(request.floor());
        apartment.setArea(request.area());
        apartment.setStatus(request.status());
        apartment.setType(request.type());
        Apartment saved = apartments.save(apartment);
        return toDetail(saved);
    }

    @Transactional
    public ApartmentDetail update(long id, ApartmentRequest request) {
        Apartment apartment = apartments.findLockedById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy căn hộ."));
        String aptNum = request.apartmentNumber().trim();
        Apartment existing = apartments.findByApartmentNumber(aptNum);
        if (existing != null && !existing.getId().equals(id)) {
            throw new ResponseStatusException(CONFLICT, "Mã căn hộ đã tồn tại.");
        }

        if (request.status() == ApartmentStatus.VACANT && hasActiveHousehold(id, LocalDate.now(BUSINESS_ZONE))) {
            throw new ResponseStatusException(CONFLICT, "Không thể chuyển căn hộ sang trạng thái trống (VACANT) khi đang có hộ gia đình hoạt động.");
        }

        apartment.setApartmentNumber(aptNum);
        apartment.setRoomNumber(request.roomNumber().trim());
        apartment.setFloor(request.floor());
        apartment.setArea(request.area());
        apartment.setStatus(request.status());
        apartment.setType(request.type());
        Apartment saved = apartments.save(apartment);
        return toDetail(saved);
    }

    @Transactional
    public void delete(long id) {
        Apartment apartment = apartments.findById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy căn hộ."));

        if (rooms.existsByApartmentId(id)) {
            throw new ResponseStatusException(CONFLICT, "Không thể xóa căn hộ đang có phòng.");
        }
        if (countRefs("SELECT COUNT(*) FROM households WHERE apartment_id = ?", id) > 0
                || countRefs("SELECT COUNT(*) FROM vehicles WHERE apartment_id = ?", id) > 0
                || countRefs("SELECT COUNT(*) FROM parking_rentals WHERE apartment_id = ?", id) > 0
                || countRefs("SELECT COUNT(*) FROM bills WHERE apartment_id = ?", id) > 0) {
            throw new ResponseStatusException(CONFLICT, "Không thể xóa căn hộ đang có dữ liệu tham chiếu (hộ gia đình, xe, hợp đồng hoặc hóa đơn).");
        }
        apartments.delete(apartment);
    }

    @Transactional
    public ApartmentDetail addRoom(long apartmentId, RoomRequest request) {
        Apartment apartment = apartments.findById(apartmentId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy căn hộ."));
        String code = request.roomCode().trim();
        if (rooms.existsByApartmentIdAndRoomCodeIgnoreCase(apartmentId, code)) {
            throw new ResponseStatusException(CONFLICT, "Mã phòng đã tồn tại trong căn hộ này.");
        }
        ApartmentRoom room = new ApartmentRoom();
        room.setApartmentId(apartmentId);
        room.setRoomCode(code);
        room.setKind(request.kind().trim());
        room.setAreaM2(request.areaM2());
        rooms.save(room);
        return toDetail(apartment);
    }

    @Transactional
    public ApartmentDetail updateRoom(long apartmentId, long roomId, RoomRequest request) {
        Apartment apartment = apartments.findById(apartmentId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy căn hộ."));
        ApartmentRoom room = rooms.findById(roomId)
                .filter(r -> r.getApartmentId().equals(apartmentId))
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy phòng thuộc căn hộ này."));
        String code = request.roomCode().trim();
        if (rooms.existsByApartmentIdAndRoomCodeIgnoreCaseAndIdNot(apartmentId, code, roomId)) {
            throw new ResponseStatusException(CONFLICT, "Mã phòng đã tồn tại trong căn hộ này.");
        }
        room.setRoomCode(code);
        room.setKind(request.kind().trim());
        room.setAreaM2(request.areaM2());
        rooms.save(room);
        return toDetail(apartment);
    }

    @Transactional
    public ApartmentDetail deleteRoom(long apartmentId, long roomId) {
        Apartment apartment = apartments.findById(apartmentId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy căn hộ."));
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
                  AND m.start_date <= ? AND (m.end_date IS NULL OR m.end_date > ?)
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
                apartment.getId(), today, today, today, today
        );

        return new ApartmentDetail(
                apartment.getId(),
                apartment.getApartmentNumber(),
                apartment.getRoomNumber(),
                apartment.getFloor(),
                apartment.getArea(),
                apartment.getStatus(),
                apartment.getType(),
                roomDetails,
                activeResidents
        );
    }

    private long countActiveResidents(Long apartmentId, LocalDate today) {
        Long count = jdbc.queryForObject(
                """
                SELECT COUNT(DISTINCT m.resident_id)
                FROM memberships m
                JOIN households h ON h.id = m.household_id
                WHERE h.apartment_id = ?
                  AND h.start_date <= ? AND (h.end_date IS NULL OR h.end_date > ?)
                  AND m.start_date <= ? AND (m.end_date IS NULL OR m.end_date > ?)
                """,
                Long.class,
                apartmentId, today, today, today, today
        );
        return count == null ? 0L : count;
    }

    private boolean hasActiveHousehold(Long apartmentId, LocalDate today) {
        Long count = jdbc.queryForObject(
                """
                SELECT COUNT(*)
                FROM households
                WHERE apartment_id = ?
                  AND start_date <= ? AND (end_date IS NULL OR end_date > ?)
                """,
                Long.class,
                apartmentId, today, today
        );
        return count != null && count > 0;
    }

    private long countRefs(String sql, Long id) {
        Long count = jdbc.queryForObject(sql, Long.class, id);
        return count == null ? 0L : count;
    }
}
