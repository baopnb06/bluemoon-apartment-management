package com.example.demo.service;

import com.example.demo.dto.ParkingDtos.Lot;
import com.example.demo.dto.ParkingDtos.LotRequest;
import com.example.demo.dto.ParkingDtos.PageResult;
import com.example.demo.dto.ParkingDtos.Rental;
import com.example.demo.dto.ParkingDtos.RentalRequest;
import com.example.demo.dto.ParkingDtos.VehicleOption;
import com.example.demo.entity.Household;
import com.example.demo.entity.Membership;
import com.example.demo.entity.ParkingLot;
import com.example.demo.entity.ParkingRental;
import com.example.demo.entity.Vehicle;
import com.example.demo.enums.ParkingLotStatus;
import com.example.demo.enums.ParkingRentalStatus;
import com.example.demo.enums.VehicleType;
import com.example.demo.repository.ParkingLotRepository;
import com.example.demo.repository.ParkingRentalRepository;
import com.example.demo.repository.VehicleRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

import static com.example.demo.enums.ParkingLotStatus.AVAILABLE;
import static com.example.demo.enums.ParkingLotStatus.OUT_OF_SERVICE;
import static com.example.demo.enums.ParkingRentalStatus.ACTIVE;
import static com.example.demo.enums.ParkingRentalStatus.CANCELLED;
import static com.example.demo.enums.ParkingRentalStatus.ENDED;
import static com.example.demo.enums.ParkingRentalStatus.RESERVED;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class ParkingService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final int WRITE_ATTEMPTS = 3;

    private final ParkingLotRepository lots;
    private final ParkingRentalRepository rentals;
    private final VehicleRepository vehicles;
    private final EntityManager entities;
    private final TransactionTemplate writes;

    public ParkingService(ParkingLotRepository lots, ParkingRentalRepository rentals, VehicleRepository vehicles,
                          EntityManager entities, PlatformTransactionManager transactions) {
        this.lots = lots;
        this.rentals = rentals;
        this.vehicles = vehicles;
        this.entities = entities;
        writes = new TransactionTemplate(transactions);
        writes.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        writes.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResult<Lot> listLots(String query, VehicleType type, ParkingLotStatus status,
                                   LocalDate from, LocalDate until, boolean freeOnly, int page, int size) {
        if (from != null) {
            validateRange(from, until);
        } else if (until != null || freeOnly) {
            throw bad("Cần chọn ngày bắt đầu để tra cứu chỗ trống.");
        }
        var result = lots.search(text(query, 100), type, status, from, until, freeOnly, page(page, size));
        Set<Long> occupied = from == null || freeOnly || result.isEmpty() ? Set.of() : new HashSet<>(
                rentals.occupiedLots(result.map(ParkingLot::getId).getContent(), from, until));
        return pageResult(result, lot -> describeLot(lot, from == null ? null :
                lot.getStatus() == AVAILABLE && !occupied.contains(lot.getId())));
    }

    @Transactional(readOnly = true)
    public Lot getLot(long id) {
        return describeLot(lots.findById(id).orElseThrow(ParkingService::missingLot), null);
    }

    public Lot saveLot(Long id, LotRequest request) {
        ParkingLot candidate = newLot(request);
        return write(() -> {
            ParkingLot lot = id == null ? candidate : lockLot(id);
            if (id != null) {
                if ((!candidate.getLotCode().equals(lot.getLotCode()) || candidate.getVehicleType() != lot.getVehicleType())
                        && !rentals.lockLotHistory(id).isEmpty()) {
                    throw conflict("Vị trí đã có lịch sử thuê; mã và loại xe được giữ cố định.");
                }
                if (candidate.getStatus() == OUT_OF_SERVICE && lot.getStatus() != OUT_OF_SERVICE
                        && !rentals.lockLotOverlap(id, today(), null, 0).isEmpty()) {
                    throw conflict("Vị trí còn hợp đồng hiện tại hoặc tương lai.");
                }
            }
            lot.setLotCode(candidate.getLotCode());
            lot.setLocation(candidate.getLocation());
            lot.setVehicleType(candidate.getVehicleType());
            lot.setStatus(candidate.getStatus());
            return describeLot(lots.saveAndFlush(lot), null);
        });
    }

    private static ParkingLot newLot(LotRequest request) {
        String code = text(request.lotCode(), 50);
        if (code == null || !code.matches("[A-Za-z0-9][A-Za-z0-9._/-]{0,49}"))
            throw BulkRows.invalid("lotCode", "Mã vị trí phải bắt đầu bằng chữ hoặc số và tối đa 50 ký tự.");
        ParkingLot lot = new ParkingLot();
        lot.setLotCode(code);
        lot.setLocation(BulkRows.field("location", () -> text(request.location(), 100)));
        lot.setVehicleType(VehicleType.valueOf(request.vehicleType()));
        lot.setStatus(ParkingLotStatus.valueOf(request.status()));
        return lot;
    }

    public int createLots(List<LotRequest> requests, boolean preview) {
        return write(() -> {
            var seen = new HashSet<String>();
            var prepared = BulkRows.prepare(requests, request -> {
                ParkingLot lot = newLot(request);
                BulkRows.unique(seen, lot.getLotCode(), "lotCode", "Mã vị trí trùng trong lô.");
                if (lots.findByLotCode(lot.getLotCode()).isPresent())
                    throw BulkRows.error(CONFLICT, "lotCode", "Mã vị trí đã tồn tại.");
                return lot;
            });
            if (!preview) BulkRows.persist(prepared, lots::saveAndFlush);
            return prepared.size();
        });
    }

    @Transactional(readOnly = true)
    public PageResult<Rental> listRentals(String query, Long lot, Long household, ParkingRentalStatus status,
                                         int page, int size) {
        if ((lot != null && lot <= 0) || (household != null && household <= 0)) {
            throw bad("Bộ lọc ID không hợp lệ.");
        }
        String search = text(query, 100);
        String plate = search == null ? null : search.replaceAll("[ .-]", "").toUpperCase(Locale.ROOT);
        if (plate != null && !plate.matches("[A-Z0-9]+")) {
            plate = null;
        }
        LocalDate today = today();
        return pageResult(rentals.search(search, plate, lot, household, status, page(page, size)),
                row -> describeRental(row, today));
    }

    @Transactional(readOnly = true)
    public Rental getRental(long id) {
        return getRental(id, today());
    }

    @Transactional(readOnly = true)
    public PageResult<VehicleOption> eligibleVehicles(long householdId, VehicleType type, String plate,
                                                      LocalDate from, LocalDate until, int page, int size) {
        validateRange(from, until);
        if (householdId <= 0) {
            throw bad("ID hộ không hợp lệ.");
        }
        if (entities.find(Household.class, householdId) == null) {
            throw new ResponseStatusException(NOT_FOUND, "Không tìm thấy hộ.");
        }
        String search = text(plate, 50);
        if (search != null) {
            search = search.replaceAll("[ .-]", "").toUpperCase(Locale.ROOT);
            if (!search.matches("[A-Z0-9]{1,20}")) {
                throw bad("Biển số tìm kiếm không hợp lệ.");
            }
        }
        return pageResult(vehicles.eligibleForRental(householdId, type, search, from, until, page(page, size)),
                vehicle -> new VehicleOption(vehicle.getId(), vehicle.getLicensePlate(), vehicle.getVehicleType(),
                        vehicle.getRegisteredFrom(), vehicle.getRegisteredUntil()));
    }

    public Rental reserve(RentalRequest request) {
        validateRange(request.startsOn(), request.endsOn());
        return write(() -> {
            // All rental writes share the vehicle row lock used by VehicleService.endRegistration.
            Vehicle vehicle = lockVehicle(request.vehicleId());
            ParkingLot lot = lockLot(request.parkingLotId());
            LocalDate today = today();
            if (request.startsOn().isBefore(today)) {
                throw bad("Ngày bắt đầu đặt chỗ phải từ hôm nay trở đi.");
            }
            validateContext(vehicle, lot, request.householdId(), request.startsOn(), request.endsOn());
            verifyNoOverlap(vehicle.getId(), lot.getId(), request.startsOn(), request.endsOn(), 0);

            ParkingRental rental = new ParkingRental();
            rental.setVehicleId(vehicle.getId());
            rental.setParkingLotId(lot.getId());
            rental.setHouseholdId(vehicle.getHouseholdId());
            rental.setVehicleType(vehicle.getVehicleType());
            rental.setStartsOn(request.startsOn());
            rental.setEndsOn(request.endsOn());
            rental.setStatus(RESERVED);
            return getRental(rentals.saveAndFlush(rental).getId(), today);
        });
    }

    public Rental activate(long id) {
        return changeRental(id, (rental, vehicle, lot, today) -> {
            if (rental.getStatus() == ACTIVE) {
                return;
            }
            if (rental.getStatus() != RESERVED || !rental.getStartsOn().equals(today)) {
                throw conflict("Chỉ kích hoạt hợp đồng đặt chỗ vào ngày bắt đầu.");
            }
            validateContext(vehicle, lot, rental.getHouseholdId(), rental.getStartsOn(), rental.getEndsOn());
            verifyNoOverlap(vehicle.getId(), lot.getId(), rental.getStartsOn(), rental.getEndsOn(), id);
            rental.setStatus(ACTIVE);
        });
    }

    public Rental end(long id, LocalDate end) {
        return changeRental(id, (rental, vehicle, lot, today) -> {
            validateRange(rental.getStartsOn(), end);
            if (rental.getStatus() == ENDED && end.equals(rental.getEndsOn())) {
                return;
            }
            if (rental.getStatus() != ACTIVE) {
                throw conflict("Chỉ kết thúc hợp đồng đã kích hoạt.");
            }
            LocalDate expected = endDate(rental, today);
            if (!end.equals(expected)) {
                throw conflict("Ngày kết thúc phải là hôm nay hoặc mốc hết hạn đã ghi nhận.");
            }
            rental.setEndsOn(end);
            rental.setStatus(ENDED);
        });
    }

    public Rental cancel(long id) {
        return changeRental(id, (rental, vehicle, lot, today) -> {
            if (rental.getStatus() == CANCELLED) {
                return;
            }
            if (rental.getStatus() != RESERVED) {
                throw conflict("Chỉ hủy hợp đồng đặt chỗ chưa kích hoạt.");
            }
            rental.setStatus(CANCELLED);
        });
    }

    private Rental changeRental(long id, RentalChange change) {
        return write(() -> {
            // Read immutable foreign keys first to acquire locks in vehicle -> lot -> rental order.
            var context = rentals.context(id).orElseThrow(ParkingService::missingRental);
            Vehicle vehicle = lockVehicle(context.getVehicleId());
            ParkingLot lot = lockLot(context.getParkingLotId());
            ParkingRental rental = rentals.findForUpdate(id).orElseThrow(ParkingService::missingRental);
            LocalDate today = today();
            change.apply(rental, vehicle, lot, today);
            rentals.flush();
            return getRental(id, today);
        });
    }

    private void validateContext(Vehicle vehicle, ParkingLot lot, long householdId, LocalDate start, LocalDate end) {
        if (vehicle.getHouseholdId() != householdId) {
            throw bad("Xe đã chọn không thuộc hộ này.");
        }
        if (lot.getVehicleType() != vehicle.getVehicleType()) {
            throw bad("Loại xe không phù hợp với vị trí đỗ.");
        }
        if (lot.getStatus() != AVAILABLE) {
            throw conflict("Vị trí đang ngừng sử dụng.");
        }
        if (!covers(vehicle.getRegisteredFrom(), vehicle.getRegisteredUntil(), start, end)) {
            throw conflict("Thời hạn thuê vượt khoảng đăng ký xe.");
        }
        Household household = entities.find(Household.class, householdId, LockModeType.PESSIMISTIC_READ);
        if (household == null || !covers(household.getStartDate(), household.getEndDate(), start, end)) {
            throw bad("Hộ phải có hiệu lực trong toàn bộ thời hạn thuê.");
        }
        if (vehicle.getRegisteredByMembershipId() != null) {
            Membership member = entities.find(Membership.class, vehicle.getRegisteredByMembershipId(),
                    LockModeType.PESSIMISTIC_READ);
            if (member == null || !member.getHouseholdId().equals(household.getId())
                    || !covers(member.getStartDate(), member.getEndDate(), start, end)) {
                throw bad("Thành viên đăng ký xe phải thuộc hộ và có hiệu lực trong thời hạn thuê.");
            }
        }
    }

    private void verifyNoOverlap(long vehicleId, long lotId, LocalDate from, LocalDate until, long excludingId) {
        if (!rentals.lockLotOverlap(lotId, from, until, excludingId).isEmpty()) {
            throw conflict("Vị trí đã có hợp đồng chồng lấn trong khoảng ngày này.");
        }
        if (!rentals.lockVehicleOverlap(vehicleId, from, until, excludingId).isEmpty()) {
            throw conflict("Xe đã có hợp đồng chồng lấn trong khoảng ngày này.");
        }
    }

    private Vehicle lockVehicle(long id) {
        return vehicles.findForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy đăng ký phương tiện."));
    }

    private ParkingLot lockLot(long id) {
        return lots.findForUpdate(id).orElseThrow(ParkingService::missingLot);
    }

    private Rental getRental(long id, LocalDate today) {
        return describeRental(rentals.detail(id).orElseThrow(ParkingService::missingRental), today);
    }

    private <T> T write(Supplier<T> action) {
        for (int attempt = 1; ; attempt++) {
            try {
                return writes.execute(transaction -> action.get());
            } catch (PessimisticLockingFailureException error) {
                if (attempt == WRITE_ATTEMPTS) {
                    throw error;
                }
            }
        }
    }

    private static LocalDate endDate(ParkingRental rental, LocalDate today) {
        return rental.getEndsOn() != null && rental.getEndsOn().isBefore(today) ? rental.getEndsOn() : today;
    }

    private static Rental describeRental(ParkingRentalRepository.Row row, LocalDate today) {
        ParkingRental rental = row.getRental();
        ParkingRentalStatus status = rental.getStatus();
        LocalDate start = rental.getStartsOn();
        LocalDate end = rental.getEndsOn();
        return new Rental(rental.getId(), rental.getParkingLotId(), rental.getVehicleId(), rental.getHouseholdId(),
                row.getLotCode(), row.getLicensePlate(), row.getHouseholdCode(), rental.getVehicleType(),
                start, end, status, status == ACTIVE && !start.isAfter(today) && (end == null || end.isAfter(today)),
                status == RESERVED && start.equals(today), status == ACTIVE && endDate(rental, today).isAfter(start),
                status == RESERVED);
    }

    private static Lot describeLot(ParkingLot lot, Boolean freeForPeriod) {
        return new Lot(lot.getId(), lot.getLotCode(), lot.getVehicleType(), lot.getStatus(), lot.getLocation(), freeForPeriod);
    }

    private static <E, D> PageResult<D> pageResult(Page<E> page, Function<E, D> map) {
        return new PageResult<>(page.map(map).getContent(), page.getNumber(), page.getTotalPages(), page.getTotalElements());
    }

    private static PageRequest page(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw bad("Thông số phân trang không hợp lệ.");
        }
        return PageRequest.of(page, size);
    }

    private static String text(String raw, int max) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String value = raw.strip();
        if (value.codePointCount(0, value.length()) > max || value.codePoints().anyMatch(Character::isISOControl)) {
            throw bad("Nội dung văn bản không hợp lệ hoặc vượt quá " + max + " ký tự.");
        }
        return value;
    }

    private static boolean covers(LocalDate start, LocalDate end, LocalDate from, LocalDate until) {
        return !from.isBefore(start) && (end == null || (until != null && !until.isAfter(end)));
    }

    private static void validateRange(LocalDate from, LocalDate until) {
        if (from.getYear() < 1000 || from.getYear() > 9999
                || (until != null && (until.getYear() > 9999 || !until.isAfter(from)))) {
            throw bad("Ngày kết thúc phải sau ngày bắt đầu và nằm trong phạm vi hợp lệ.");
        }
    }

    private static LocalDate today() {
        return LocalDate.now(BUSINESS_ZONE);
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(BAD_REQUEST, message);
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(CONFLICT, message);
    }

    private static ResponseStatusException missingLot() {
        return new ResponseStatusException(NOT_FOUND, "Không tìm thấy vị trí đỗ.");
    }

    private static ResponseStatusException missingRental() {
        return new ResponseStatusException(NOT_FOUND, "Không tìm thấy hợp đồng thuê.");
    }

    @FunctionalInterface
    private interface RentalChange {
        void apply(ParkingRental rental, Vehicle vehicle, ParkingLot lot, LocalDate today);
    }
}
