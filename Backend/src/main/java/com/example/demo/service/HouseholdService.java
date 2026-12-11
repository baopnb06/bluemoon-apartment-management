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
import com.example.demo.dto.HouseholdDtos.ResidentOption;
import com.example.demo.dto.HouseholdDtos.TransferHeadRequest;
import com.example.demo.dto.HouseholdDtos.UpdateHouseholdRequest;
import com.example.demo.dto.HouseholdDtos.UpdateMemberRequest;
import com.example.demo.entity.Apartment;
import com.example.demo.entity.Household;
import com.example.demo.entity.Membership;
import com.example.demo.entity.Resident;
import com.example.demo.enums.ApartmentStatus;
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

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;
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

    /** Updates household metadata and interval while preserving apartment identity and invariants. */
    public HouseholdDetail updateHousehold(long id, UpdateHouseholdRequest request) {
        checkPositiveId(id, "ID hộ không hợp lệ.");
        String code = householdCode(request.householdCode());
        String phone = BusinessInput.phone(request.contactPhone(), true);
        validateInterval(request.startDate(), request.endDate());

        return write(() -> {
            Household current = households.findById(id).orElseThrow(HouseholdService::missingHousehold);
            Apartment apartment = apartments.findLockedById(current.getApartmentId())
                    .orElseThrow(HouseholdService::missingApartment);
            Household household = households.findLockedById(id).orElseThrow(HouseholdService::missingHousehold);
            LocalDate asOf = today();
            boolean wasActive = lifecycle(household.getStartDate(), household.getEndDate(), asOf) == LifecycleStatus.ACTIVE;
            if (!Objects.equals(request.apartmentId(), apartment.getId())) {
                throw conflict("Không thể đổi căn hộ của hộ hiện có; hãy kết thúc hộ và tạo hộ mới.");
            }
            ensureUniqueHouseholdCode(code, id);
            ensureNoApartmentOverlap(apartment.getId(), request.startDate(), request.endDate(), id);

            List<Membership> householdMembers = memberships.findByHouseholdIdOrderByStartDateAscIdAsc(id);
            lockResidents(householdMembers.stream().map(Membership::getResidentId).toList());
            ensureNoHouseholdDownstreamConflict(id, request.startDate(), request.endDate());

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
            Household current = households.findById(id).orElseThrow(HouseholdService::missingHousehold);
            Apartment apartment = apartments.findLockedById(current.getApartmentId())
                    .orElseThrow(HouseholdService::missingApartment);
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
            for (Membership member : householdMembers) {
                if (!member.getStartDate().isBefore(endDate)) {
                    throw conflict("Hộ có thành viên bắt đầu từ hoặc sau ngày kết thúc dự kiến.");
                }
            }
            lockResidents(householdMembers.stream().map(Membership::getResidentId).toList());

            ensureNoHouseholdDownstreamConflict(id, household.getStartDate(), endDate);
            for (Membership member : householdMembers) {
                if (member.getEndDate() == null || member.getEndDate().isAfter(endDate)) {
                    ensureNoMembershipDownstreamConflict(member.getId(), member.getStartDate(), endDate);
                }
            }

            household.setEndDate(endDate);
            for (Membership member : householdMembers) {
                if (member.getEndDate() == null || member.getEndDate().isAfter(endDate)) {
                    member.setEndDate(endDate);
                }
            }
            validateHouseholdInvariants(household, householdMembers);
            entities.flush();
            syncApartmentOccupancy(apartment, household, wasActive, asOf);
            return buildDetail(household, asOf);
        });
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
                throw conflict("Căn hộ đã có hộ gia đình chồng lấn trong khoảng thời gian này.");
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
        if (!vehicles.lockConflictingForHousehold(householdId, newStart, newEnd).isEmpty()) {
            throw conflict("Không thể thay đổi thời hạn hộ vì còn đăng ký phương tiện vượt quá khoảng hiệu lực.");
        }
        if (!parkingRentals.lockConflictingForHousehold(householdId, newStart, newEnd).isEmpty()) {
            throw conflict("Không thể thay đổi thời hạn hộ vì còn hợp đồng đỗ xe vượt quá khoảng hiệu lực.");
        }
        if (!utilityCharges.lockConflictingForHousehold(householdId, newStart, newEnd).isEmpty()) {
            throw conflict("Không thể thay đổi thời hạn hộ vì còn chứng từ tiện ích ngoài khoảng hiệu lực mới.");
        }
        if (!bills.lockConflictingForHousehold(householdId, newStart, newEnd).isEmpty()) {
            throw conflict("Không thể thay đổi thời hạn hộ vì còn khoản thu phát sinh ngoài khoảng hiệu lực mới.");
        }
    }

    private void ensureNoMembershipDownstreamConflict(long membershipId, LocalDate newStart, LocalDate newEnd) {
        if (!vehicles.lockConflictingForMembership(membershipId, newStart, newEnd).isEmpty()) {
            throw conflict("Không thể thay đổi thời hạn thành viên vì còn phương tiện đứng tên vượt quá khoảng hiệu lực.");
        }
        if (!residenceEvents.lockConflictingForMembership(membershipId, newStart, newEnd).isEmpty()) {
            throw conflict("Không thể thay đổi thời hạn thành viên vì còn biến động cư trú nằm ngoài khoảng hiệu lực.");
        }
    }

    private void validateHouseholdInvariants(Household household, List<Membership> householdMembers) {
        for (Membership member : householdMembers) {
            if (!contains(household.getStartDate(), household.getEndDate(),
                    member.getStartDate(), member.getEndDate())) {
                throw conflict("Khoảng hiệu lực của thành viên phải nằm trong khoảng hiệu lực của hộ.");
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
            throw conflict("Hộ gia đình phải có chủ hộ ngay từ ngày bắt đầu.");
        }
        for (int i = 1; i < heads.size(); i++) {
            LocalDate previousEnd = heads.get(i - 1).getEndDate();
            LocalDate currentStart = heads.get(i).getStartDate();
            if (previousEnd == null || currentStart.isBefore(previousEnd)) {
                throw conflict("Hộ gia đình không được có nhiều chủ hộ chồng lấn.");
            }
            if (currentStart.isAfter(previousEnd)) {
                throw conflict("Hộ gia đình không được có khoảng trống không có chủ hộ.");
            }
        }
        LocalDate lastHeadEnd = heads.get(heads.size() - 1).getEndDate();
        if (!Objects.equals(lastHeadEnd, household.getEndDate())) {
            throw conflict("Chủ hộ phải phủ kín toàn bộ thời gian hoạt động của hộ.");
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
