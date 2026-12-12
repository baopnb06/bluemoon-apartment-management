package com.example.demo.service;

import com.example.demo.dto.VehicleDtos.Detail;
import com.example.demo.dto.VehicleDtos.HouseholdOption;
import com.example.demo.dto.VehicleDtos.Listing;
import com.example.demo.dto.VehicleDtos.MembershipOption;
import com.example.demo.dto.VehicleDtos.Registration;
import com.example.demo.dto.VehicleDtos.Status;
import com.example.demo.entity.Household;
import com.example.demo.entity.Membership;
import com.example.demo.entity.Vehicle;
import com.example.demo.enums.VehicleType;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.VehicleRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.dao.PessimisticLockingFailureException;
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
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class VehicleService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final int CREATE_ATTEMPTS = 3;

    private final VehicleRepository vehicles;
    private final HouseholdRepository households;
    private final BillRepository bills;
    private final EntityManager entities;
    private final TransactionTemplate creation;

    public VehicleService(VehicleRepository vehicles, HouseholdRepository households, BillRepository bills, EntityManager entities,
                          PlatformTransactionManager transactionManager) {
        this.vehicles = vehicles;
        this.households = households;
        this.bills = bills;
        this.entities = entities;
        creation = new TransactionTemplate(transactionManager);
        creation.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        creation.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Transactional(readOnly = true)
    public Listing list(String plate, VehicleType type, Long household, Status status, int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (household != null && household <= 0)) {
            throw new ResponseStatusException(BAD_REQUEST, "Bộ lọc hoặc thông số phân trang không hợp lệ.");
        }
        String search = plate == null || plate.isBlank() ? null : normalize(plate, 1);
        LocalDate today = today();
        var result = vehicles.search(search, type, household, status == null ? null : status.name(),
                today, PageRequest.of(page, size));
        return new Listing(result.map(vehicle -> detail(vehicle, today)).getContent(), page,
                result.getTotalPages(), result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public Detail get(long id) {
        return detail(vehicles.findById(id).orElseThrow(VehicleService::missing), today());
    }

    @Transactional(readOnly = true)
    public List<HouseholdOption> householdOptions() {
        return vehicles.householdOptions();
    }

    @Transactional(readOnly = true)
    public List<MembershipOption> membershipOptions(long householdId) {
        if (!households.existsById(householdId)) {
            throw new ResponseStatusException(NOT_FOUND, "Không tìm thấy hộ.");
        }
        return vehicles.membershipOptions(householdId);
    }

    public Detail create(Registration request) {
        String plate = normalize(request.licensePlate(), 5);
        validateDates(request.registeredFrom(), request.registeredUntil());
        return createInTransaction(() -> detail(vehicles.saveAndFlush(prepareVehicle(request, plate)), today()));
    }

    public int createMany(List<Registration> requests, boolean preview) {
        return createInTransaction(() -> {
            var seen = new java.util.HashSet<String>();
            var prepared = BulkRows.prepare(requests, request -> {
                String plate = BulkRows.field("licensePlate", () -> normalize(request.licensePlate(), 5));
                BulkRows.unique(seen, plate, "licensePlate", "Biển số trùng trong lô.");
                BulkRows.field("registeredUntil", () -> { validateDates(request.registeredFrom(), request.registeredUntil()); return null; });
                return prepareVehicle(request, plate);
            });
            if (!preview) BulkRows.persist(prepared, vehicles::saveAndFlush);
            return prepared.size();
        });
    }

    private <T> T createInTransaction(java.util.function.Supplier<T> action) {
        for (int attempt = 1; ; attempt++) {
            try {
                return creation.execute(transaction -> action.get());
            } catch (PessimisticLockingFailureException ex) {
                // Empty ranges can share gap locks and deadlock at INSERT. Retry from a new transaction.
                if (attempt == CREATE_ATTEMPTS) {
                    throw ex;
                }
            }
        }
    }

    private Vehicle prepareVehicle(Registration request, String plate) {
        validateContext(request);
        for (Vehicle existing : vehicles.lockPlateRegistrations(plate)) {
            if ((request.registeredUntil() == null || existing.getRegisteredFrom().isBefore(request.registeredUntil()))
                    && (existing.getRegisteredUntil() == null
                        || request.registeredFrom().isBefore(existing.getRegisteredUntil()))) {
                throw BulkRows.error(CONFLICT, "licensePlate", "Biển số đã có đăng ký chồng lấn trong khoảng ngày này.");
            }
        }

        Vehicle vehicle = new Vehicle();
        vehicle.setHouseholdId(request.householdId());
        vehicle.setRegisteredByMembershipId(request.registeredByMembershipId());
        vehicle.setLicensePlate(plate);
        vehicle.setVehicleType(VehicleType.valueOf(request.vehicleType()));
        vehicle.setRegisteredFrom(request.registeredFrom());
        vehicle.setRegisteredUntil(request.registeredUntil());
        return vehicle;
    }

    @Transactional
    public Detail update(long id, Registration request) {
        Vehicle vehicle = vehicles.findForUpdate(id).orElseThrow(VehicleService::missing);
        LocalDate today = today();
        String plate = normalize(request.licensePlate(), 5);
        validateDates(request.registeredFrom(), request.registeredUntil());
        if (!vehicle.getHouseholdId().equals(request.householdId())
                || !vehicle.getLicensePlate().equals(plate)
                || !vehicle.getVehicleType().name().equals(request.vehicleType())
                || !vehicle.getRegisteredFrom().equals(request.registeredFrom())
                || !Objects.equals(vehicle.getRegisteredUntil(), request.registeredUntil())) {
            throw new ResponseStatusException(CONFLICT, "Ngày đăng ký, hộ, biển số và loại xe là thông tin cố định.");
        }
        if (Objects.equals(vehicle.getRegisteredByMembershipId(), request.registeredByMembershipId())) {
            return detail(vehicle, today);
        }
        if (!vehicle.getRegisteredFrom().isAfter(today)) {
            throw new ResponseStatusException(CONFLICT, "Chỉ được đổi người đăng ký trước ngày bắt đầu.");
        }
        validateContext(request);
        vehicle.setRegisteredByMembershipId(request.registeredByMembershipId());
        return detail(vehicle, today);
    }

    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public Detail endRegistration(long id, LocalDate end) {
        Vehicle vehicle = vehicles.findForUpdate(id).orElseThrow(VehicleService::missing);
        LocalDate today = today();
        validateDates(vehicle.getRegisteredFrom(), end);
        if (end.equals(vehicle.getRegisteredUntil())) {
            return detail(vehicle, today);
        }
        if (end.isBefore(today)) {
            throw new ResponseStatusException(BAD_REQUEST, "Ngày kết thúc phải từ hôm nay trở đi.");
        }
        if (vehicle.getRegisteredUntil() != null && end.isAfter(vehicle.getRegisteredUntil())) {
            throw new ResponseStatusException(CONFLICT, "Chỉ được rút ngắn thời hạn đăng ký hiện có.");
        }
        if (!vehicles.lockRentalsBeyondEnd(id, end).isEmpty()) {
            throw new ResponseStatusException(CONFLICT, "Hợp đồng đỗ xe vượt quá ngày kết thúc đăng ký.");
        }
        if (bills.hasParkingSnapshotAtAffectedCutoff(vehicle.getHouseholdId(),
                vehicle.getVehicleType().name() + "_PARKING", end, vehicle.getRegisteredUntil())) {
            throw new ResponseStatusException(CONFLICT,
                    "Ngày kết thúc ảnh hưởng kỳ phí gửi xe đã phát hành. Hãy chọn ngày sau mốc chốt đã phát hành.");
        }
        vehicle.setRegisteredUntil(end);
        return detail(vehicle, today);
    }

    private void validateContext(Registration request) {
        Household household = entities.find(Household.class, request.householdId(), LockModeType.PESSIMISTIC_READ);
        if (household == null) {
            throw new ResponseStatusException(NOT_FOUND, "Không tìm thấy hộ.");
        }
        if (!covers(household.getStartDate(), household.getEndDate(), request)) {
            throw new ResponseStatusException(BAD_REQUEST, "Hộ phải có hiệu lực trong toàn bộ khoảng đăng ký.");
        }
        if (request.registeredByMembershipId() != null) {
            Membership membership = entities.find(Membership.class, request.registeredByMembershipId(),
                    LockModeType.PESSIMISTIC_READ);
            if (membership == null) {
                throw new ResponseStatusException(NOT_FOUND, "Không tìm thấy thành viên đăng ký.");
            }
            if (!household.getId().equals(membership.getHouseholdId())
                    || !covers(membership.getStartDate(), membership.getEndDate(), request)) {
                throw new ResponseStatusException(BAD_REQUEST,
                        "Thành viên phải thuộc hộ và có hiệu lực trong toàn bộ khoảng đăng ký.");
            }
        }
    }

    private static boolean covers(LocalDate start, LocalDate end, Registration request) {
        return !request.registeredFrom().isBefore(start)
                && (end == null || (request.registeredUntil() != null && !request.registeredUntil().isAfter(end)));
    }

    private static void validateDates(LocalDate start, LocalDate end) {
        if (start.getYear() < 1000 || start.getYear() > 9999
                || (end != null && (end.getYear() > 9999 || !end.isAfter(start)))) {
            throw new ResponseStatusException(BAD_REQUEST, "Ngày kết thúc phải sau ngày bắt đầu và nằm trong phạm vi hợp lệ.");
        }
    }

    private static String normalize(String raw, int minLength) {
        if (!raw.matches("[A-Za-z0-9 .-]+")) {
            throw new ResponseStatusException(BAD_REQUEST, "Biển số chỉ gồm chữ, số, dấu chấm, dấu gạch ngang và khoảng trắng.");
        }
        String plate = raw.replaceAll("[ .-]", "").toUpperCase(Locale.ROOT);
        if (plate.length() < minLength || plate.length() > 20) {
            throw new ResponseStatusException(BAD_REQUEST, "Biển số phải có từ " + minLength + " đến 20 ký tự sau chuẩn hóa.");
        }
        return plate;
    }

    private static Detail detail(Vehicle vehicle, LocalDate today) {
        Status status = Status.ACTIVE;
        if (vehicle.getRegisteredFrom().isAfter(today)) {
            status = Status.SCHEDULED;
        } else if (vehicle.getRegisteredUntil() != null && !vehicle.getRegisteredUntil().isAfter(today)) {
            status = Status.ENDED;
        }
        return new Detail(vehicle.getId(), vehicle.getHouseholdId(), vehicle.getRegisteredByMembershipId(),
                vehicle.getLicensePlate(), vehicle.getVehicleType(), vehicle.getRegisteredFrom(),
                vehicle.getRegisteredUntil(), status);
    }

    private static LocalDate today() {
        return LocalDate.now(BUSINESS_ZONE);
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(NOT_FOUND, "Không tìm thấy đăng ký phương tiện.");
    }
}
