package com.example.demo.service;

import com.example.demo.dto.BillIssuanceDtos.IssueBillCommand;
import com.example.demo.dto.BillIssuanceDtos.IssueBillResult;
import com.example.demo.dto.FeeContributionDtos.AddParticipantRequest;
import com.example.demo.dto.FeeContributionDtos.AddParticipantsRequest;
import com.example.demo.dto.FeeContributionDtos.AddParticipantsResult;
import com.example.demo.dto.FeeContributionDtos.ContributionPayment;
import com.example.demo.dto.FeeContributionDtos.Overview;
import com.example.demo.dto.FeeContributionDtos.Participant;
import com.example.demo.dto.FeeContributionDtos.ParticipantOption;
import com.example.demo.entity.Apartment;
import com.example.demo.entity.Bill;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.entity.Household;
import com.example.demo.entity.Payment;
import com.example.demo.enums.CalculationBasis;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.FeeObligation;
import com.example.demo.enums.PaymentStatus;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.FeeCampaignRepository;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class FeeContributionService {
    private static final String SOURCE_KEY_PREFIX = "FEE02:";

    private final FeeCampaignRepository campaigns;
    private final BillRepository bills;
    private final PaymentRepository payments;
    private final HouseholdRepository households;
    private final ApartmentRepository apartments;
    private final BillIssuanceService billIssuance;

    public FeeContributionService(
            FeeCampaignRepository campaigns,
            BillRepository bills,
            PaymentRepository payments,
            HouseholdRepository households,
            ApartmentRepository apartments,
            BillIssuanceService billIssuance
    ) {
        this.campaigns = campaigns;
        this.bills = bills;
        this.payments = payments;
        this.households = households;
        this.apartments = apartments;
        this.billIssuance = billIssuance;
    }

    @Transactional(readOnly = true)
    public Overview getOverview(long campaignId) {
        FeeCampaign campaign = findCampaign(campaignId);
        requireVoluntaryCampaign(campaign);

        List<Bill> participationBills = bills.findByCampaignIdOrderByIdDesc(campaignId);
        List<Long> billIds = participationBills.stream().map(Bill::getId).toList();
        List<Payment> history = billIds.isEmpty() ? List.of() : payments.findByBillIdInOrderByBillIdAscIdAsc(billIds);
        Map<Long, List<Payment>> paymentsByBill = history.stream()
                .collect(Collectors.groupingBy(Payment::getBillId));
        Set<Long> householdIds = participationBills.stream().map(Bill::getHouseholdId).collect(Collectors.toSet());
        Map<Long, Household> householdById = households.findAllById(householdIds).stream()
                .collect(Collectors.toMap(Household::getId, Function.identity()));

        BigDecimal totalContributed = history.stream()
                .filter(payment -> payment.getStatus() == PaymentStatus.PAID)
                .map(Payment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        List<Participant> participants = participationBills.stream()
                .map(bill -> toParticipant(bill, householdById.get(bill.getHouseholdId()),
                        paymentsByBill.getOrDefault(bill.getId(), List.of())))
                .toList();

        return new Overview(
                campaign.getId(), campaign.getCampaignCode(), campaign.getTargetAmount(), totalContributed,
                participationBills.size(),
                history.stream().filter(p -> p.getStatus() == PaymentStatus.PAID).count(),
                history.stream().filter(p -> p.getStatus() == PaymentStatus.FAILED).count(),
                history.stream().filter(p -> p.getStatus() == PaymentStatus.REFUNDED).count(),
                participants
        );
    }

    @Transactional(readOnly = true)
    public List<ParticipantOption> participantOptions(long campaignId, String keyword) {
        FeeCampaign campaign = findCampaign(campaignId);
        requireVoluntaryCampaign(campaign);
        if (campaign.getStatus() != FeeCampaignStatus.OPEN) {
            throw new ResponseStatusException(CONFLICT, "Chá»‰ Ä‘á»£t Ä‘ang OPEN má»›i nháº­n thÃªm há»™ tham gia.");
        }

        Set<Long> alreadyParticipating = bills.findByCampaignIdOrderByIdDesc(campaignId).stream()
                .map(Bill::getHouseholdId)
                .collect(Collectors.toSet());
        String normalizedKeyword = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        return households.utilityOptions(campaign.getStartsOn(), campaign.getEndsOn()).stream()
                .filter(option -> !alreadyParticipating.contains(option.getId()))
                .filter(option -> normalizedKeyword.isEmpty()
                        || option.getHouseholdCode().toLowerCase(Locale.ROOT).contains(normalizedKeyword)
                        || option.getApartmentNumber().toLowerCase(Locale.ROOT).contains(normalizedKeyword))
                .map(option -> new ParticipantOption(option.getId(), option.getHouseholdCode(),
                        option.getApartmentNumber(), option.getStartDate(), option.getEndDate()))
                .toList();
    }

    @Transactional
    public IssueBillResult addParticipant(long campaignId, AddParticipantRequest request) {
        return addParticipants(campaignId, new AddParticipantsRequest(List.of(request.householdId())))
                .results().get(0);
    }

    @Transactional
    public AddParticipantsResult addParticipants(long campaignId, AddParticipantsRequest request) {
        if (request == null || request.householdIds() == null || request.householdIds().isEmpty()) {
            throw new ResponseStatusException(BAD_REQUEST, "Pháº£i chá»n Ã­t nháº¥t má»™t há»™ tham gia.");
        }
        List<Long> householdIds = request.householdIds();
        if (householdIds.stream().distinct().count() != householdIds.size()) {
            throw new ResponseStatusException(BAD_REQUEST, "Danh sÃ¡ch há»™ tham gia bá»‹ trÃ¹ng.");
        }

        FeeCampaign campaign = campaigns.findLockedById(campaignId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "KhÃ´ng tÃ¬m tháº¥y Ä‘á»£t thu."));
        requireVoluntaryCampaign(campaign);
        if (campaign.getStatus() != FeeCampaignStatus.OPEN) {
            throw new ResponseStatusException(CONFLICT, "Chá»‰ Ä‘á»£t Ä‘ang OPEN má»›i nháº­n thÃªm há»™ tham gia.");
        }

        List<IssueBillResult> results = new ArrayList<>(householdIds.size());
        for (Long householdId : householdIds) {
            Household household = households.findById(householdId)
                    .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "KhÃ´ng tÃ¬m tháº¥y há»™ gia Ä‘Ã¬nh " + householdId + "."));
            Apartment apartment = apartments.findById(household.getApartmentId())
                    .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "KhÃ´ng tÃ¬m tháº¥y cÄƒn há»™ cá»§a há»™ gia Ä‘Ã¬nh."));

            results.add(billIssuance.issueBill(new IssueBillCommand(
                    campaign.getId(), YearMonth.from(campaign.getBillingMonth()), campaign.getFeeTypeCode(),
                    household.getId(), apartment.getId(), apartment.getApartmentNumber(),
                    null, null, null, null, campaign.getDueDate(), campaign.getName(),
                    sourceKey(campaignId, household.getId()), null
            )));
        }

        int created = (int) results.stream().filter(result -> result.outcome().name().equals("CREATED")).count();
        return new AddParticipantsResult(created, results.size() - created, results);
    }

    private FeeCampaign findCampaign(long campaignId) {
        return campaigns.findById(campaignId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "KhÃ´ng tÃ¬m tháº¥y Ä‘á»£t thu."));
    }

    private static void requireVoluntaryCampaign(FeeCampaign campaign) {
        if (campaign.getObligation() != FeeObligation.VOLUNTARY
                || campaign.getCalculationBasis() != CalculationBasis.OPEN_CONTRIBUTION) {
            throw new ResponseStatusException(CONFLICT,
                    "Thao tÃ¡c nÃ y chá»‰ Ã¡p dá»¥ng cho Ä‘á»£t VOLUNTARY / OPEN_CONTRIBUTION.");
        }
    }

    private static String sourceKey(long campaignId, long householdId) {
        return SOURCE_KEY_PREFIX + campaignId + ":HOUSEHOLD:" + householdId;
    }

    private static Participant toParticipant(Bill bill, Household household, List<Payment> payments) {
        String state;
        if (payments.isEmpty()) {
            state = "NO_TRANSACTION";
        } else if (payments.stream().anyMatch(p -> p.getStatus() == PaymentStatus.PAID)) {
            state = "PAID";
        } else if (payments.stream().anyMatch(p -> p.getStatus() == PaymentStatus.REFUNDED)) {
            state = "REFUNDED";
        } else if (payments.stream().anyMatch(p -> p.getStatus() == PaymentStatus.FAILED)) {
            state = "FAILED";
        } else {
            state = "PENDING";
        }

        List<ContributionPayment> paymentItems = payments.stream()
                .sorted(Comparator.comparing(Payment::getRecordedAt,
                        Comparator.nullsLast(Comparator.naturalOrder())).thenComparing(Payment::getId))
                .map(payment -> new ContributionPayment(
                        payment.getId(), payment.getPayerResidentId(), payment.getReceiptNumber(),
                        payment.getMethod(), payment.getPaymentChannel(), payment.getAmount(), payment.getStatus(),
                        payment.getPaidAt(), payment.getRecordedAt(), payment.getExternalReference()))
                .toList();

        return new Participant(bill.getId(), bill.getHouseholdId(),
                household == null ? null : household.getHouseholdCode(), bill.getApartmentNumber(), state, paymentItems);
    }
}
