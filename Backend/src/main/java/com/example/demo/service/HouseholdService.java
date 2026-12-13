package com.example.demo.service;

import com.example.demo.validation.BusinessInput;

import com.example.demo.dto.HouseholdDtos.AddMemberRequest;
import com.example.demo.dto.HouseholdDtos.ApartmentOption;
import com.example.demo.dto.HouseholdDtos.CreateHouseholdRequest;
import com.example.demo.dto.HouseholdDtos.HouseholdDetail;
import com.example.demo.dto.HouseholdDtos.HouseholdSummary;
import com.example.demo.dto.HouseholdDtos.LifecycleStatus;
import com.example.demo.dto.HouseholdDtos.MembershipDetail;
import com.example.demo.dto.HouseholdDtos.PageResult;
import com.example.demo.dto.HouseholdDtos.PeriodPreview;
import com.example.demo.dto.HouseholdDtos.ResidentOption;
import com.example.demo.dto.HouseholdDtos.TransferHeadRequest;
import com.example.demo.dto.HouseholdDtos.UpdateHouseholdRequest;
import com.example.demo.dto.HouseholdDtos.UpdateMemberRequest;
import com.example.demo.entity.Apartment;
import com.example.demo.entity.Household;
import com.example.demo.entity.Membership;
import com.example.demo.entity.Resident;
import com.example.demo.enums.ApartmentStatus;
import com.example.demo.enums.ResidenceEventType;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.repository.MembershipRepository;
import com.example.demo.repository.MembershipRepository.MemberRow;
import com.example.demo.repository.ParkingRentalRepository;
import com.example.demo.repository.ResidenceEventRepository;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.UtilityChargeRepository;
import com.example.demo.repository.VehicleRepository;
import jakarta.persistence.EntityManager;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Supplier;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class HouseholdService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final int WRITE_ATTEMPTS = 3;
    private static final String DEFAULT_HEAD_RELATIONSHIP = "Chủ hộ";
    private static final String DEFAULT_MEMBER_RELATIONSHIP = "Thành viên";

    private final HouseholdRepository households;
    private final MembershipRepository memberships;
    private final ApartmentRepository apartments;
    private final ResidentRepository residents;
    private final VehicleRepository vehicles;
    private final ParkingRentalRepository parkingRentals;
    private final UtilityChargeRepository utilityCharges;
    private final BillRepository bills;
    private final ResidenceEventRepository residenceEvents;
    private final EntityManager entities;
    private final TransactionTemplate writes;
    private final SystemResident systemResident;

    public HouseholdService(HouseholdRepository households,
                            MembershipRepository memberships,
                            ApartmentRepository apartments,
                            ResidentRepository residents,
                            VehicleRepository vehicles,
                            ParkingRentalRepository parkingRentals,
                            UtilityChargeRepository utilityCharges,
                            BillRepository bills,
                            ResidenceEventRepository residenceEvents,
                            EntityManager entities,
                            PlatformTransactionManager transactionManager, SystemResident systemResident) {
        this.households = households;
        this.memberships = memberships;
        this.apartments = apartments;
        this.residents = residents;
        this.vehicles = vehicles;
        this.parkingRentals = parkingRentals;
        this.utilityCharges = utilityCharges;
        this.bills = bills;
        this.residenceEvents = residenceEvents;
        this.entities = entities;
        this.systemResident = systemResident;
        this.writes = new TransactionTemplate(transactionManager);
        this.writes.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        this.writes.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Transactional(readOnly = true)
    public PageResult<HouseholdSummary> list(String query, Long apartmentId, LifecycleStatus status, int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (apartmentId != null && apartmentId <= 0)) {
            throw bad("Bộ lọc hoặc thông số phân trang không hợp lệ.");
        }
        String normalizedQuery = normalizeOptional(query, 100);
        LocalDate today = today();
        var result = households.search(normalizedQuery, apartmentId, status == null ? null : status.name(),
                today, PageRequest.of(page, size));
        List<Long> ids = result.getContent().stream().map(row -> row.getHousehold().getId()).toList();
        Map<Long, List<MemberRow>> rowsByHousehold = new HashMap<>();
        if (!ids.isEmpty()) {
            for (MemberRow row : memberships.findRowsByHouseholdIdIn(ids)) {
                rowsByHousehold.computeIfAbsent(row.getMembership().getHouseholdId(), key -> new ArrayList<>()).add(row);
            }
        }
        List<HouseholdSummary> items = result.getContent().stream()
                .map(row -> summarize(row.getHousehold(), row.getApartmentNumber(),
                        rowsByHousehold.getOrDefault(row.getHousehold().getId(), List.of()), today))
                .toList();
        return new PageResult<>(items, page, result.getTotalPages(), result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public HouseholdDetail get(long id) {
        checkPositiveId(id, "ID hộ không hợp lệ.");
        Household household = households.findById(id).orElseThrow(HouseholdService::missingHousehold);
        return buildDetail(household, today());
    }

    @Transactional(readOnly = true)
    public List<ApartmentOption> apartmentOptions() {
        return apartments.findAllByOrderByApartmentNumberAscIdAsc().stream()
                .map(a -> new ApartmentOption(a.getId(), a.getApartmentNumber(), a.getRoomNumber(),
                        a.getFloor(), a.getArea(), a.getStatus()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ResidentOption> residentOptions() {
        long systemId = systemResident.idOrZero();
        return residents.findAllByOrderByFullNameAscIdAsc().stream()
                .filter(r -> r.getId() != systemId)
                .map(r -> new ResidentOption(r.getId(), r.getFullName(), r.getPhone(), r.getEmail(), r.getStatus()))
                .toList();
    }

    /** Creates a household and its initial head-of-household membership in a single transaction. */
    public HouseholdDetail createHousehold(CreateHouseholdRequest request) {
        String code = householdCode(request.householdCode());
        String phone = BusinessInput.phone(request.contactPhone(), true);
        String headRelation = normalizeOptional(request.headRelationshipToHead(), 40);
        if (headRelation == null) {
            headRelation = DEFAULT_HEAD_RELATIONSHIP;
        }
        boolean headPrimary = request.headPrimaryResidence() == null || request.headPrimaryResidence();
        validateInterval(request.startDate(), request.endDate());
        String finalHeadRelation = headRelation;

        return write(() -> {
            Apartment apartment = apartments.findLockedById(request.apartmentId())
                    .orElseThrow(HouseholdService::missingApartment);
            lockResidents(List.of(request.headResidentId()));
            systemResident.requireResident(request.headResidentId());
            ensureUniqueHouseholdCode(code, null);
            ensureNoApartmentOverlap(apartment.getId(), request.startDate(), request.endDate(), null);
            if (headPrimary) {
                ensureNoPrimaryOverlap(request.headResidentId(), request.startDate(), request.endDate(), null);
            }

            Household household = new Household();
            household.setApartmentId(apartment.getId());
            household.setHouseholdCode(code);
            household.setContactPhone(phone);
            household.setStartDate(request.startDate());
            household.setEndDate(request.endDate());
            Household saved = households.saveAndFlush(household);

            Membership head = new Membership();
            head.setHouseholdId(saved.getId());
            head.setResidentId(request.headResidentId());
            head.setRelationshipToHead(finalHeadRelation);
            head.setHead(true);
            head.setPrimaryResidence(headPrimary);
            head.setStartDate(saved.getStartDate());
            head.setEndDate(saved.getEndDate());
            memberships.saveAndFlush(head);

            LocalDate asOf = today();
            syncApartmentOccupancy(apartment, saved, false, asOf);
            return buildDetail(saved, asOf);
        });
    }

    public PeriodPreview previewPeriod(long id, UpdateHouseholdRequest request) {
        checkPositiveId(id, "ID hộ không hợp lệ.");
        String code = householdCode(request.householdCode());
        BusinessInput.phone(request.contactPhone(), true);
        validateInterval(request.startDate(), request.endDate());
        return write(() -> {
            Apartment apartment = lockHouseholdApartment(id);
            Household household = households.findLockedById(id).orElseThrow(HouseholdService::missingHousehold);
            validateHouseholdUpdate(household, apartment, request, code);
            List<Membership> members = memberships.findByHouseholdIdOrderByStartDateAscIdAsc(id);
            lockResidents(members.stream().map(Membership::getResidentId).toList());
            LocalDate asOf = today();
            PeriodPlan plan = planPeriodChange(household, members, request.startDate(), request.endDate(), asOf);
            List<MembershipDetail> details = buildDetail(household, asOf).memberships();
            return new PeriodPreview(household.getEndDate(), request.endDate(), plan.shortening(), plan.revision(),
                    details.stream().filter(member -> plan.requiredIds().contains(member.id())).toList(),
                    details.stream().filter(member -> plan.optionalIds().contains(member.id())).toList());
        });
    }

    /** Updates metadata and applies a confirmed period change alongside affected memberships. */
    public HouseholdDetail updateHousehold(long id, UpdateHouseholdRequest request) {
        checkPositiveId(id, "ID hộ không hợp lệ.");
        String code = householdCode(request.householdCode());
        String phone = BusinessInput.phone(request.contactPhone(), true);
        validateInterval(request.startDate(), request.endDate());

        return write(() -> {
            Apartment apartment = lockHouseholdApartment(id);
            Household household = households.findLockedById(id).orElseThrow(HouseholdService::missingHousehold);
            LocalDate asOf = today();
            boolean wasActive = lifecycle(household.getStartDate(), household.getEndDate(), asOf) == LifecycleStatus.ACTIVE;
            validateHouseholdUpdate(household, apartment, request, code);

            List<Membership> householdMembers = memberships.findByHouseholdIdOrderByStartDateAscIdAsc(id);
            lockResidents(householdMembers.stream().map(Membership::getResidentId).toList());
            if (!Objects.equals(household.getEndDate(), request.endDate()) || request.periodConfirmation() != null) {
                var confirmation = request.periodConfirmation();
                if (confirmation == null) {
                    throw conflict("Vui lòng xem trước và xác nhận các thay đổi thời hạn của hộ.");
                }
                PeriodPlan plan = planPeriodChange(household, householdMembers, request.startDate(), request.endDate(), asOf);
                if (!plan.revision().equals(confirmation.revision())) {
                    throw conflict("Thông tin thời hạn hoặc danh sách thành viên đã thay đổi. Vui lòng xem trước lại.");
                }
                Set<String> optionalIds = new HashSet<>(confirmation.extendMemberIds());
                Set<String> eligible = new HashSet<>(plan.optionalIds().stream().map(String::valueOf).toList());
                if (!eligible.containsAll(optionalIds)) {
                    throw conflict("Lựa chọn gia hạn gồm thành viên không đủ điều kiện. Vui lòng xem trước lại.");
                }
                applyPeriodChange(householdMembers, plan, optionalIds, request.endDate());
            } else {
                ensureNoHouseholdDownstreamConflict(id, request.startDate(), request.endDate());
            }

            household.setHouseholdCode(code);
            household.setContactPhone(phone);
            household.setStartDate(request.startDate());
            household.setEndDate(request.endDate());

            validateHouseholdInvariants(household, householdMembers);
            Household saved = households.saveAndFlush(household);
            syncApartmentOccupancy(apartment, saved, wasActive, asOf);
            return buildDetail(saved, asOf);
        });
    }

    /** Ends a household and any active memberships on endDate after checking downstream references. */
    public HouseholdDetail endHousehold(long id, LocalDate endDate) {
        checkPositiveId(id, "ID hộ không hợp lệ.");
        if (endDate == null || endDate.getYear() < 1000 || endDate.getYear() > 9999) {
            throw bad("Ngày kết thúc không hợp lệ.");
        }

        return write(() -> {
            Apartment apartment = lockHouseholdApartment(id);
            Household household = households.findLockedById(id).orElseThrow(HouseholdService::missingHousehold);
            LocalDate asOf = today();
            boolean wasActive = lifecycle(household.getStartDate(), household.getEndDate(), asOf) == LifecycleStatus.ACTIVE;
            validateInterval(household.getStartDate(), endDate);
            if (endDate.equals(household.getEndDate())) {
                return buildDetail(household, today());
            }
            if (household.getEndDate() != null && endDate.isAfter(household.getEndDate())) {
                throw conflict("Chỉ được rút ngắn ngày kết thúc của hộ hiện có.");
            }

            List<Membership> householdMembers = memberships.findByHouseholdIdOrderByStartDateAscIdAsc(id);
            lockResidents(householdMembers.stream().map(Membership::getResidentId).toList());
            PeriodPlan plan = planPeriodChange(household, householdMembers, household.getStartDate(), endDate, asOf);
            applyPeriodChange(householdMembers, plan, Set.of(), endDate);

            household.setEndDate(endDate);
            validateHouseholdInvariants(household, householdMembers);
            entities.flush();
            syncApartmentOccupancy(apartment, household, wasActive, asOf);
            return buildDetail(household, asOf);
        });
    }

    private Apartment lockHouseholdApartment(long id) {
        long apartmentId = households.findApartmentId(id).orElseThrow(HouseholdService::missingHousehold);
        return apartments.findLockedById(apartmentId).orElseThrow(HouseholdService::missingApartment);
    }

    private void validateHouseholdUpdate(Household household, Apartment apartment, UpdateHouseholdRequest request,
                                         String code) {
        if (!Objects.equals(request.apartmentId(), apartment.getId())) {
            throw conflict("Không thể đổi căn hộ của hộ hiện có; hãy kết thúc hộ và tạo hộ mới.");
        }
        ensureUniqueHouseholdCode(code, household.getId());
        ensureNoApartmentOverlap(apartment.getId(), request.startDate(), request.endDate(), household.getId());
    }

    private record PeriodPlan(boolean shortening, String revision, Set<Long> requiredIds, Set<Long> optionalIds) {}

    private PeriodPlan planPeriodChange(Household household, List<Membership> members, LocalDate newStart,
                                        LocalDate newEnd, LocalDate asOf) {
        LocalDate oldEnd = household.getEndDate();
        if (Objects.equals(oldEnd, newEnd)) {
            throw conflict("Ngày kết thúc của hộ chưa thay đổi. Nếu vừa cập nhật, vui lòng tải lại chi tiết hộ.");
        }
        if (!newStart.equals(household.getStartDate())) {
            throw conflict("Khi đổi ngày kết thúc, ngày bắt đầu của hộ phải giữ nguyên (" + household.getStartDate() + ").");
        }
        if (oldEnd != null && !oldEnd.isAfter(asOf)) {
            throw conflict("Hộ đã kết thúc từ " + oldEnd + ". Hãy tạo giai đoạn cư trú mới để giữ lịch sử.");
        }
        boolean shortening = newEnd != null && (oldEnd == null || newEnd.isBefore(oldEnd));
        if (shortening && newEnd.isBefore(asOf)) {
            throw conflict("Không thể rút ngắn thời hạn hộ về " + newEnd + " vì ngày này đã qua.");
        }
        validateHouseholdInvariants(household, members);
        ensureNoHouseholdDownstreamConflict(household.getId(), newStart, newEnd);

        Set<Long> required = new HashSet<>();
        Set<Long> optional = new HashSet<>();
        if (shortening) {
            for (Membership member : members) {
                if (!member.getStartDate().isBefore(newEnd)) {
                    throw conflict(memberLabel(member) + " bắt đầu từ " + member.getStartDate()
                            + ", không thể rút ngắn thời hạn hộ đến trước " + newEnd + ".");
                }
                if (member.getEndDate() == null || member.getEndDate().isAfter(newEnd)) {
                    ensureNoMembershipDownstreamConflict(member.getId(), member.getStartDate(), newEnd);
                    required.add(member.getId());
                }
            }
        } else {
            List<Membership> atBoundary = members.stream().filter(member -> oldEnd.equals(member.getEndDate())).toList();
            Set<Long> exits = new HashSet<>(residenceEvents.findMembershipIdsWithEvents(
                    atBoundary.stream().map(Membership::getId).toList(), List.of(ResidenceEventType.MOVE_OUT, ResidenceEventType.DEATH)));
            long systemId = systemResident.idOrZero();
            for (Membership member : atBoundary) {
                boolean unavailable = exits.contains(member.getId()) || member.getResidentId() == systemId;
                if (member.isHead()) {
                    if (unavailable) {
                        throw conflict(memberLabel(member) + " không thể tiếp tục làm chủ hộ từ " + oldEnd
                                + ". Hãy chuyển chủ hộ trước khi gia hạn.");
                    }
                    checkMemberExtension(member, newEnd);
                    required.add(member.getId());
                } else if (!unavailable) {
                    optional.add(member.getId());
                }
            }
        }
        // Include the dates and affected membership rows so a confirmation cannot apply a stale proposal.
        StringBuilder snapshot = new StringBuilder().append(household.getId()).append('|').append(newStart)
                .append('|').append(oldEnd).append('|').append(newEnd);
        for (Membership member : members) {
            snapshot.append('|').append(member.getId()).append(':').append(member.getStartDate())
                    .append(':').append(member.getEndDate()).append(':').append(member.isHead())
                    .append(':').append(member.isPrimaryResidence()).append(':').append(required.contains(member.getId()))
                    .append(':').append(optional.contains(member.getId()));
        }
        return new PeriodPlan(shortening, UUID.nameUUIDFromBytes(snapshot.toString().getBytes(StandardCharsets.UTF_8)).toString(),
                required, optional);
    }

    private void applyPeriodChange(List<Membership> members, PeriodPlan plan, Set<String> optional, LocalDate newEnd) {
        for (Membership member : members) {
            boolean selected = optional.contains(String.valueOf(member.getId()));
            if (selected) {
                checkMemberExtension(member, newEnd);
            }
            if (selected || plan.requiredIds().contains(member.getId())) {
                member.setEndDate(newEnd);
            }
        }
    }

    private void checkMemberExtension(Membership member, LocalDate newEnd) {
        if (!member.isPrimaryResidence()) {
            return;
        }
        for (Membership existing : memberships.findPrimaryByResidentId(member.getResidentId())) {
            if (!existing.getId().equals(member.getId())
                    && overlaps(existing.getStartDate(), existing.getEndDate(), member.getEndDate(), newEnd)) {
                throw conflict(memberLabel(member) + " có nơi ở chính tại hộ #" + existing.getHouseholdId()
                        + " trong thời gian " + intervalLabel(existing.getStartDate(), existing.getEndDate()) + ".");
            }
        }
    }

    private static String memberLabel(Membership member) {
        return (member.isHead() ? "Chủ hộ" : "Thành viên") + " #" + member.getId()
                + " (cư dân #" + member.getResidentId() + ")";
    }

    private static String intervalLabel(LocalDate start, LocalDate end) {
        return "từ " + start + (end == null ? ", không có ngày kết thúc" : " đến trước " + end);
    }

    private void syncApartmentOccupancy(Apartment apartment, Household household, boolean wasActive, LocalDate asOf) {
        boolean active = lifecycle(household.getStartDate(), household.getEndDate(), asOf) == LifecycleStatus.ACTIVE;
        if (active && (apartment.getStatus() == null || apartment.getStatus() == ApartmentStatus.VACANT)) {
            apartment.setStatus(ApartmentStatus.OCCUPIED);
        } else if (wasActive && !active && (apartment.getResidentIds() == null || apartment.getResidentIds().isEmpty())
                && !households.hasEffectiveHousehold(apartment.getId(), asOf)) {
            apartment.setStatus(ApartmentStatus.VACANT);
        }
    }

    /** Adds a member to an existing household within its effective interval. */
    public HouseholdDetail addMember(long householdId, AddMemberRequest request) {
        checkPositiveId(householdId, "ID hộ không hợp lệ.");
        String relationship = normalizeRequired(request.relationshipToHead(), 40, "Quan hệ với chủ hộ");
        validateInterval(request.startDate(), request.endDate());

        return write(() -> {
            Household household = households.findLockedById(householdId).orElseThrow(HouseholdService::missingHousehold);
            lockResidents(List.of(request.residentId()));
            systemResident.requireResident(request.residentId());

            if (!contains(household.getStartDate(), household.getEndDate(), request.startDate(), request.endDate())) {
                throw bad("Khoảng hiệu lực của thành viên phải nằm trong khoảng hiệu lực của hộ.");
            }
            List<Membership> householdMembers = new ArrayList<>(
                    memberships.findByHouseholdIdOrderByStartDateAscIdAsc(householdId));
            for (Membership existing : householdMembers) {
                if (existing.getResidentId().equals(request.residentId())
                        && overlaps(existing.getStartDate(), existing.getEndDate(),
                                request.startDate(), request.endDate())) {
                    throw conflict("Cư dân đã có tư cách thành viên chồng lấn trong hộ này.");
                }
            }
            if (request.primaryResidence()) {
                ensureNoPrimaryOverlap(request.residentId(), request.startDate(), request.endDate(), null);
            }

            Membership member = new Membership();
            member.setHouseholdId(householdId);
            member.setResidentId(request.residentId());
            member.setRelationshipToHead(relationship);
            member.setHead(request.head());
            member.setPrimaryResidence(request.primaryResidence());
            member.setStartDate(request.startDate());
            member.setEndDate(request.endDate());

            householdMembers.add(member);
            validateHouseholdInvariants(household, householdMembers);
            memberships.saveAndFlush(member);
            return buildDetail(household, today());
        });
    }

    /** Updates a membership's relationship, primary flag, or effective interval. */
    public HouseholdDetail updateMember(long householdId, long membershipId, UpdateMemberRequest request) {
        checkPositiveId(householdId, "ID hộ không hợp lệ.");
        checkPositiveId(membershipId, "ID thành viên không hợp lệ.");
        String relationship = normalizeRequired(request.relationshipToHead(), 40, "Quan hệ với chủ hộ");
        validateInterval(request.startDate(), request.endDate());

        return write(() -> {
            Household household = households.findLockedById(householdId).orElseThrow(HouseholdService::missingHousehold);
            List<Membership> householdMembers = memberships.findByHouseholdIdOrderByStartDateAscIdAsc(householdId);
            Membership target = householdMembers.stream()
                    .filter(m -> m.getId().equals(membershipId))
                    .findFirst()
                    .orElseThrow(HouseholdService::missingMembership);
            lockResidents(List.of(target.getResidentId()));
            systemResident.requireResident(target.getResidentId());

            if (!contains(household.getStartDate(), household.getEndDate(), request.startDate(), request.endDate())) {
                throw bad("Khoảng hiệu lực của thành viên phải nằm trong khoảng hiệu lực của hộ.");
            }
            for (Membership existing : householdMembers) {
                if (!existing.getId().equals(membershipId)
                        && existing.getResidentId().equals(target.getResidentId())
                        && overlaps(existing.getStartDate(), existing.getEndDate(),
                                request.startDate(), request.endDate())) {
                    throw conflict("Cư dân đã có tư cách thành viên chồng lấn trong hộ này.");
                }
            }
            if (request.primaryResidence()) {
                ensureNoPrimaryOverlap(target.getResidentId(), request.startDate(), request.endDate(), membershipId);
            }
            ensureNoMembershipDownstreamConflict(membershipId, request.startDate(), request.endDate());

            target.setRelationshipToHead(relationship);
            target.setPrimaryResidence(request.primaryResidence());
            target.setStartDate(request.startDate());
            target.setEndDate(request.endDate());

            validateHouseholdInvariants(household, householdMembers);
            entities.flush();
            return buildDetail(household, today());
        });
    }

    /** Ends a non-head membership on endDate while preserving historical records. */
    public HouseholdDetail endMember(long householdId, long membershipId, LocalDate endDate) {
        checkPositiveId(householdId, "ID hộ không hợp lệ.");
        checkPositiveId(membershipId, "ID thành viên không hợp lệ.");
        if (endDate == null || endDate.getYear() < 1000 || endDate.getYear() > 9999) {
            throw bad("Ngày kết thúc không hợp lệ.");
        }

        return write(() -> {
            Household household = households.findLockedById(householdId).orElseThrow(HouseholdService::missingHousehold);
            List<Membership> householdMembers = memberships.findByHouseholdIdOrderByStartDateAscIdAsc(householdId);
            Membership target = householdMembers.stream()
                    .filter(m -> m.getId().equals(membershipId))
                    .findFirst()
                    .orElseThrow(HouseholdService::missingMembership);
            lockResidents(List.of(target.getResidentId()));

            validateInterval(target.getStartDate(), endDate);
            if (endDate.equals(target.getEndDate())) {
                return buildDetail(household, today());
            }
            if (target.getEndDate() != null && endDate.isAfter(target.getEndDate())) {
                throw conflict("Chỉ được rút ngắn ngày kết thúc của thành viên.");
            }
            if (target.isHead() && !Objects.equals(endDate, household.getEndDate())) {
                throw conflict("Không thể kết thúc trực tiếp chủ hộ; hãy chuyển chủ hộ trước hoặc kết thúc hộ.");
            }
            ensureNoMembershipDownstreamConflict(membershipId, target.getStartDate(), endDate);

            target.setEndDate(endDate);
            validateHouseholdInvariants(household, householdMembers);
            entities.flush();
            return buildDetail(household, today());
        });
    }

    /**
     * Atomically transfers head-of-household to an active member on effectiveDate,
     * creating successor membership stages without breaking head coverage or open-row constraints.
     */
    public HouseholdDetail transferHead(long householdId, TransferHeadRequest request) {
        checkPositiveId(householdId, "ID hộ không hợp lệ.");
        LocalDate effectiveDate = request.effectiveDate();
        if (effectiveDate == null || effectiveDate.getYear() < 1000 || effectiveDate.getYear() > 9999) {
            throw bad("Ngày hiệu lực chuyển chủ hộ không hợp lệ.");
        }
        String newHeadRelation = normalizeOptional(request.newHeadRelationship(), 40);
        if (newHeadRelation == null) {
            newHeadRelation = DEFAULT_HEAD_RELATIONSHIP;
        }
        boolean keepOldHead = request.keepPreviousHeadAsMember() == null || request.keepPreviousHeadAsMember();
        String oldHeadRelation = normalizeOptional(request.previousHeadRelationship(), 40);
        if (oldHeadRelation == null) {
            oldHeadRelation = DEFAULT_MEMBER_RELATIONSHIP;
        }
        String finalNewHeadRelation = newHeadRelation;
        String finalOldHeadRelation = oldHeadRelation;

        return write(() -> {
            Household household = households.findLockedById(householdId).orElseThrow(HouseholdService::missingHousehold);
            if (effectiveDate.isBefore(household.getStartDate())
                    || (household.getEndDate() != null && !effectiveDate.isBefore(household.getEndDate()))) {
                throw bad("Ngày chuyển chủ hộ phải nằm trong khoảng hiệu lực của hộ.");
            }

            List<Membership> householdMembers = new ArrayList<>(
                    memberships.findByHouseholdIdOrderByStartDateAscIdAsc(householdId));
            Membership newHead = householdMembers.stream()
                    .filter(m -> m.getId().equals(request.newHeadMembershipId()))
                    .findFirst()
                    .orElseThrow(HouseholdService::missingMembership);

            Membership oldHead = householdMembers.stream()
                    .filter(m -> m.isHead() && !m.getStartDate().isAfter(effectiveDate)
                            && (m.getEndDate() == null || m.getEndDate().isAfter(effectiveDate)))
                    .findFirst()
                    .orElseThrow(() -> conflict("Không xác định được chủ hộ đang hiệu lực tại ngày chuyển."));

            if (newHead.getId().equals(oldHead.getId())) {
                throw conflict("Thành viên được chọn hiện đã là chủ hộ.");
            }
            if (newHead.getStartDate().isAfter(effectiveDate)
                    || (newHead.getEndDate() != null && !newHead.getEndDate().isAfter(effectiveDate))) {
                throw conflict("Thành viên nhận quyền chủ hộ phải đang hiệu lực tại ngày chuyển.");
            }
            if (!effectiveDate.isAfter(oldHead.getStartDate())) {
                throw bad("Ngày chuyển chủ hộ phải sau ngày bắt đầu giai đoạn chủ hộ hiện tại.");
            }

            lockResidents(List.of(oldHead.getResidentId(), newHead.getResidentId()));
            systemResident.requireResident(newHead.getResidentId());

            ensureNoMembershipDownstreamConflict(oldHead.getId(), oldHead.getStartDate(), effectiveDate);
            if (effectiveDate.isAfter(newHead.getStartDate())) {
                ensureNoMembershipDownstreamConflict(newHead.getId(), newHead.getStartDate(), effectiveDate);
            }

            LocalDate oldHeadEnd = oldHead.getEndDate();
            LocalDate newHeadEnd = newHead.getEndDate();
            if (!Objects.equals(oldHeadEnd, newHeadEnd)
                    && (newHeadEnd != null && (oldHeadEnd == null || newHeadEnd.isBefore(oldHeadEnd)))) {
                throw conflict("Thời hạn thành viên nhận quyền chủ hộ không phủ hết giai đoạn chủ hộ còn lại.");
            }

            // Close current head first so MySQL generated UNIQUE keys on open head/primary release before insert.
            oldHead.setEndDate(effectiveDate);
            entities.flush();

            if (keepOldHead) {
                Membership demoted = new Membership();
                demoted.setHouseholdId(householdId);
                demoted.setResidentId(oldHead.getResidentId());
                demoted.setRelationshipToHead(finalOldHeadRelation);
                demoted.setHead(false);
                demoted.setPrimaryResidence(oldHead.isPrimaryResidence());
                demoted.setStartDate(effectiveDate);
                demoted.setEndDate(oldHeadEnd);
                memberships.save(demoted);
                householdMembers.add(demoted);
            }

            if (effectiveDate.isAfter(newHead.getStartDate())) {
                newHead.setEndDate(effectiveDate);
                entities.flush();

                Membership promoted = new Membership();
                promoted.setHouseholdId(householdId);
                promoted.setResidentId(newHead.getResidentId());
                promoted.setRelationshipToHead(finalNewHeadRelation);
                promoted.setHead(true);
                promoted.setPrimaryResidence(newHead.isPrimaryResidence());
                promoted.setStartDate(effectiveDate);
                promoted.setEndDate(newHeadEnd);
                memberships.save(promoted);
                householdMembers.add(promoted);
            } else {
                newHead.setHead(true);
                newHead.setRelationshipToHead(finalNewHeadRelation);
            }

            validateHouseholdInvariants(household, householdMembers);
            entities.flush();
            return buildDetail(household, today());
        });
    }

    private <T> T write(Supplier<T> action) {
        for (int attempt = 1; ; attempt++) {
            try {
                return writes.execute(status -> action.get());
            } catch (PessimisticLockingFailureException ex) {
                if (attempt == WRITE_ATTEMPTS) {
                    throw ex;
                }
            }
        }
    }

    private void lockResidents(List<Long> residentIds) {
        TreeSet<Long> ordered = new TreeSet<>(residentIds);
        List<Resident> locked = residents.findLockedByIdInOrdered(ordered);
        if (locked.size() != ordered.size()) {
            throw missingResident();
        }
    }

    private static String householdCode(String input) {
        return BusinessInput.code(input, BusinessInput.HOUSEHOLD_CODE, 32,
                "Mã hộ chỉ gồm chữ, số và dấu gạch ngang phân cách, tối đa 32 ký tự.");
    }

    private void ensureUniqueHouseholdCode(String code, Long excludingId) {
        households.findByHouseholdCodeIgnoreCase(code).ifPresent(existing -> {
            if (!existing.getId().equals(excludingId)) {
                throw conflict("Mã hộ gia đình đã tồn tại.");
            }
        });
    }

    private void ensureNoApartmentOverlap(Long apartmentId, LocalDate start, LocalDate end, Long excludingId) {
        for (Household existing : households.findByApartmentIdOrderByStartDateAscIdAsc(apartmentId)) {
            if (!existing.getId().equals(excludingId)
                    && overlaps(existing.getStartDate(), existing.getEndDate(), start, end)) {
                throw conflict("Căn hộ đã có hộ " + existing.getHouseholdCode() + " chồng lấn, hoạt động "
                        + intervalLabel(existing.getStartDate(), existing.getEndDate()) + ".");
            }
        }
    }

    private void ensureNoPrimaryOverlap(Long residentId, LocalDate start, LocalDate end, Long excludingMembershipId) {
        for (Membership existing : memberships.findPrimaryByResidentId(residentId)) {
            if (!existing.getId().equals(excludingMembershipId)
                    && overlaps(existing.getStartDate(), existing.getEndDate(), start, end)) {
                throw conflict("Cư dân đã có nơi ở chính khác chồng lấn trong khoảng thời gian này.");
            }
        }
    }

    private void ensureNoHouseholdDownstreamConflict(long householdId, LocalDate newStart, LocalDate newEnd) {
        String interval = intervalLabel(newStart, newEnd);
        ensureNoConflict(vehicles.lockConflictingForHousehold(householdId, newStart, newEnd),
                "Đăng ký phương tiện", interval);
        ensureNoConflict(parkingRentals.lockConflictingForHousehold(householdId, newStart, newEnd),
                "Hợp đồng đỗ xe", interval);
        ensureNoConflict(utilityCharges.lockConflictingForHousehold(householdId, newStart, newEnd),
                "Chứng từ tiện ích", interval);
        ensureNoConflict(bills.lockConflictingForHousehold(householdId, newStart, newEnd),
                "Khoản thu", interval);
    }

    private void ensureNoMembershipDownstreamConflict(long membershipId, LocalDate newStart, LocalDate newEnd) {
        String interval = "của thành viên #" + membershipId + " " + intervalLabel(newStart, newEnd);
        ensureNoConflict(vehicles.lockConflictingForMembership(membershipId, newStart, newEnd),
                "Đăng ký phương tiện", interval);
        ensureNoConflict(residenceEvents.lockConflictingForMembership(membershipId, newStart, newEnd),
                "Biến động cư trú", interval);
    }

    private static void ensureNoConflict(List<Long> ids, String description, String interval) {
        if (!ids.isEmpty()) {
            throw conflict(description + " #" + ids.get(0) + " nằm ngoài khoảng hiệu lực mới " + interval + ".");
        }
    }

    private void validateHouseholdInvariants(Household household, List<Membership> householdMembers) {
        for (Membership member : householdMembers) {
            if (!contains(household.getStartDate(), household.getEndDate(),
                    member.getStartDate(), member.getEndDate())) {
                throw conflict(memberLabel(member) + " có hiệu lực " + intervalLabel(member.getStartDate(), member.getEndDate())
                        + ", nằm ngoài thời hạn của hộ " + intervalLabel(household.getStartDate(), household.getEndDate()) + ".");
            }
        }

        List<Membership> heads = householdMembers.stream()
                .filter(Membership::isHead)
                .sorted(Comparator.comparing(Membership::getStartDate)
                        .thenComparing(m -> m.getId() == null ? Long.MAX_VALUE : m.getId()))
                .toList();
        if (heads.isEmpty()) {
            throw conflict("Hộ gia đình phải có đúng một chủ hộ trong suốt thời gian hoạt động.");
        }
        if (!heads.get(0).getStartDate().equals(household.getStartDate())) {
            throw conflict("Hộ thiếu chủ hộ từ " + household.getStartDate() + " đến trước " + heads.get(0).getStartDate() + ".");
        }
        for (int i = 1; i < heads.size(); i++) {
            LocalDate previousEnd = heads.get(i - 1).getEndDate();
            LocalDate currentStart = heads.get(i).getStartDate();
            if (previousEnd == null || currentStart.isBefore(previousEnd)) {
                throw conflict(memberLabel(heads.get(i - 1)) + " và " + memberLabel(heads.get(i))
                        + " chồng lấn từ " + currentStart + ".");
            }
            if (currentStart.isAfter(previousEnd)) {
                throw conflict("Hộ thiếu chủ hộ từ " + previousEnd + " đến trước " + currentStart + ".");
            }
        }
        LocalDate lastHeadEnd = heads.get(heads.size() - 1).getEndDate();
        if (!Objects.equals(lastHeadEnd, household.getEndDate())) {
            throw conflict("Hộ thiếu chủ hộ " + intervalLabel(lastHeadEnd, household.getEndDate()) + ".");
        }
    }

    private HouseholdSummary summarize(Household household, String apartmentNumber,
                                       List<MemberRow> memberRows, LocalDate today) {
        MemberRow head = memberRows.stream()
                .filter(row -> row.getMembership().isHead()
                        && lifecycle(row.getMembership().getStartDate(), row.getMembership().getEndDate(), today)
                        == LifecycleStatus.ACTIVE)
                .findFirst()
                .orElseGet(() -> memberRows.stream()
                        .filter(row -> row.getMembership().isHead())
                        .findFirst()
                        .orElse(null));
        long systemId = systemResident.idOrZero();
        int activeCount = (int) memberRows.stream()
                .filter(row -> row.getMembership().getResidentId() != systemId)
                .filter(row -> lifecycle(row.getMembership().getStartDate(), row.getMembership().getEndDate(), today)
                        == LifecycleStatus.ACTIVE)
                .count();
        return new HouseholdSummary(
                household.getId(),
                household.getApartmentId(),
                apartmentNumber,
                household.getHouseholdCode(),
                household.getContactPhone(),
                household.getStartDate(),
                household.getEndDate(),
                lifecycle(household.getStartDate(), household.getEndDate(), today),
                head == null ? null : head.getMembership().getResidentId(),
                head == null ? null : head.getFullName(),
                activeCount,
                memberRows.size()
        );
    }

    private HouseholdDetail buildDetail(Household household, LocalDate today) {
        Apartment apartment = apartments.findById(household.getApartmentId())
                .orElseThrow(HouseholdService::missingApartment);
        long systemId = systemResident.idOrZero();
        List<MembershipDetail> memberDetails = memberships.findRowsByHouseholdIdIn(List.of(household.getId())).stream()
                .map(row -> {
                    Membership m = row.getMembership();
                    return new MembershipDetail(
                            m.getId(),
                            m.getHouseholdId(),
                            m.getResidentId(),
                            row.getFullName(),
                            row.getPhone(),
                            row.getEmail(),
                            m.getRelationshipToHead(),
                            m.isHead(),
                            m.isPrimaryResidence(),
                            m.getStartDate(),
                            m.getEndDate(),
                            lifecycle(m.getStartDate(), m.getEndDate(), today),
                            m.getResidentId() == systemId
                    );
                })
                .toList();
        return new HouseholdDetail(
                household.getId(),
                household.getApartmentId(),
                apartment.getApartmentNumber(),
                apartment.getFloor(),
                apartment.getArea(),
                household.getHouseholdCode(),
                household.getContactPhone(),
                household.getStartDate(),
                household.getEndDate(),
                lifecycle(household.getStartDate(), household.getEndDate(), today),
                memberDetails
        );
    }

    private static LifecycleStatus lifecycle(LocalDate start, LocalDate end, LocalDate today) {
        if (start.isAfter(today)) {
            return LifecycleStatus.SCHEDULED;
        }
        if (end != null && !end.isAfter(today)) {
            return LifecycleStatus.ENDED;
        }
        return LifecycleStatus.ACTIVE;
    }

    private static boolean overlaps(LocalDate startA, LocalDate endA, LocalDate startB, LocalDate endB) {
        return (endA == null || startB.isBefore(endA))
                && (endB == null || startA.isBefore(endB));
    }

    private static boolean contains(LocalDate outerStart, LocalDate outerEnd, LocalDate innerStart, LocalDate innerEnd) {
        return !innerStart.isBefore(outerStart)
                && (outerEnd == null || (innerEnd != null && !innerEnd.isAfter(outerEnd)));
    }

    private static void validateInterval(LocalDate start, LocalDate end) {
        if (start == null || start.getYear() < 1000 || start.getYear() > 9999
                || (end != null && (end.getYear() > 9999 || !end.isAfter(start)))) {
            throw bad("Ngày kết thúc phải sau ngày bắt đầu và nằm trong phạm vi hợp lệ.");
        }
    }

    private static String normalizeRequired(String raw, int maxLength, String fieldName) {
        String trimmed = normalizeOptional(raw, maxLength);
        if (trimmed == null) {
            throw bad(fieldName + " không được để trống.");
        }
        return trimmed;
    }

    private static String normalizeOptional(String raw, int maxLength) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw bad("Độ dài trường vượt quá " + maxLength + " ký tự.");
        }
        return trimmed;
    }

    private static void checkPositiveId(long id, String message) {
        if (id <= 0) {
            throw bad(message);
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

    private static ResponseStatusException missingHousehold() {
        return new ResponseStatusException(NOT_FOUND, "Không tìm thấy hộ gia đình.");
    }

    private static ResponseStatusException missingApartment() {
        return new ResponseStatusException(NOT_FOUND, "Không tìm thấy căn hộ.");
    }

    private static ResponseStatusException missingResident() {
        return new ResponseStatusException(NOT_FOUND, "Không tìm thấy cư dân.");
    }

    private static ResponseStatusException missingMembership() {
        return new ResponseStatusException(NOT_FOUND, "Không tìm thấy thành viên trong hộ.");
    }
}
