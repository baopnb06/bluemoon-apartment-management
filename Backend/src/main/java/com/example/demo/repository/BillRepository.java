package com.example.demo.repository;

import com.example.demo.entity.Bill;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.BillType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
public interface BillRepository extends JpaRepository<Bill, Long>, JpaSpecificationExecutor<Bill> {
    interface CampaignBillStats {
        Long getCampaignId();
        long getBillCount();
        BigDecimal getTotalAmountDue();
    }

    @Query("SELECT b FROM Bill b WHERE b.campaignId = :campaignId AND b.householdId = :householdId AND b.adHoc = false")
    Optional<Bill> findByCampaignIdAndHouseholdId(@Param("campaignId") Long campaignId, @Param("householdId") Long householdId);

    Optional<Bill> findBySourceKey(String sourceKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Bill b WHERE b.sourceKey = :sourceKey")
    Optional<Bill> findLockedBySourceKey(@Param("sourceKey") String sourceKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Bill b WHERE b.campaignId = :campaignId AND b.householdId = :householdId AND b.adHoc = false")
    Optional<Bill> findLockedByCampaignIdAndHouseholdId(
            @Param("campaignId") Long campaignId,
            @Param("householdId") Long householdId
    );

    long countByCampaignId(Long campaignId);

    List<Bill> findByCampaignIdOrderByIdDesc(Long campaignId);

    List<Bill> findByHouseholdIdInOrderByIdDesc(Collection<Long> householdIds);

    List<Bill> findByApartmentNumberInAndCampaignIdIsNullOrderByIdDesc(Collection<String> apartmentNumbers);

    @Query("""
            SELECT b.campaignId AS campaignId,
                   COUNT(b) AS billCount,
                   COALESCE(SUM(CASE WHEN b.status <> com.example.demo.enums.BillStatus.CANCELLED
                                    THEN b.amountDue ELSE 0 END), 0) AS totalAmountDue
            FROM Bill b
            WHERE b.campaignId IN :campaignIds
            GROUP BY b.campaignId
            """)
    List<CampaignBillStats> summarizeByCampaignIds(@Param("campaignIds") Collection<Long> campaignIds);

    List<Bill> findByBillingInvoiceIdOrderById(Long invoiceId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Bill b WHERE b.id IN :ids ORDER BY b.id ASC")
    List<Bill> lockByIdsAscending(@Param("ids") Collection<Long> ids);

    @Query("""
            SELECT b FROM Bill b LEFT JOIN FeeCampaign c ON c.id = b.campaignId
            WHERE (:billingMonth IS NULL OR c.billingMonth = :billingMonth)
              AND (:householdId IS NULL OR b.householdId = :householdId)
              AND (:apartmentId IS NULL OR EXISTS (
                  SELECT 1 FROM Household h WHERE h.id = b.householdId AND h.apartmentId = :apartmentId))
              AND (:feeTypeCode IS NULL OR c.feeTypeCode = :feeTypeCode)
              AND (:status IS NULL OR b.status = :status)
            ORDER BY b.id DESC
            """)
    List<Bill> filterBillingBills(@Param("billingMonth") LocalDate billingMonth,
                                  @Param("householdId") Long householdId,
                                  @Param("apartmentId") Long apartmentId,
                                  @Param("feeTypeCode") String feeTypeCode,
                                  @Param("status") BillStatus status);

    @Query("""
            SELECT b FROM Bill b LEFT JOIN FeeCampaign c ON c.id = b.campaignId
            WHERE (:billingMonth IS NULL OR c.billingMonth = :billingMonth)
              AND (:householdId IS NULL OR b.householdId = :householdId)
              AND (:apartmentNumber IS NULL OR LOWER(b.apartmentNumber) LIKE LOWER(CONCAT('%', :apartmentNumber, '%')))
              AND (:feeTypeCode IS NULL OR c.feeTypeCode = :feeTypeCode)
              AND (:status IS NULL OR b.status = :status)
            ORDER BY b.id DESC
            """)
    List<Bill> searchAdminBills(@Param("billingMonth") LocalDate billingMonth,
                                @Param("householdId") Long householdId,
                                @Param("apartmentNumber") String apartmentNumber,
                                @Param("feeTypeCode") String feeTypeCode,
                                @Param("status") BillStatus status);

    @Query("""
            SELECT b FROM Bill b LEFT JOIN FeeCampaign c ON c.id = b.campaignId
            WHERE b.householdId = :householdId AND b.obligation = com.example.demo.enums.FeeObligation.MANDATORY
              AND b.billingInvoiceId IS NULL AND b.invoiceId IS NULL AND b.amountDue IS NOT NULL
              AND b.status = com.example.demo.enums.BillStatus.UNPAID
              AND (:billingMonth IS NULL OR c.billingMonth = :billingMonth)
            ORDER BY b.id ASC
            """)
    List<Bill> findAvailableMandatory(@Param("householdId") Long householdId,
                                      @Param("billingMonth") LocalDate billingMonth);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Bill b WHERE b.billingInvoiceId = :invoiceId ORDER BY b.id")
    List<Bill> findLockedByBillingInvoiceIdOrderById(@Param("invoiceId") Long invoiceId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Bill b WHERE b.id = :id")
    Optional<Bill> findLockedById(@Param("id") Long id);

    List<Bill> findAllByCampaignIdIsNull();

    Optional<Bill> findByIdAndCampaignIdIsNull(Long id);

    Set<Bill> findByIdInAndCampaignIdIsNull(Set<Long> billIds);
    
    List<Bill> findByStatus(BillStatus status);

    List<Bill> findByPaymentReferenceCode(String referenceCode);
    
    @Query("SELECT b FROM Bill b WHERE b.apartmentNumber = :apartmentNumber AND b.status = :status AND b.invoiceId IS NULL AND b.campaignId IS NULL")
    List<Bill> findByApartmentNumberAndStatus(@Param("apartmentNumber") String apartmentNumber, @Param("status") BillStatus status);
    
    @Query("SELECT b FROM Bill b WHERE b.apartmentNumber = :apartmentNumber AND b.billType = :billType AND b.status = :status")
    List<Bill> findByApartmentNumberAndBillTypeAndStatus(
            @Param("apartmentNumber") String apartmentNumber,
            @Param("billType") String billType,
            @Param("status") BillStatus status);
    
    @Query("SELECT b FROM Bill b WHERE b.apartmentNumber = :apartmentNumber AND b.billType = :billType AND b.status = :status AND b.dueDate = :dueDate")
    List<Bill> findByApartmentNumberAndBillTypeAndStatusAndDueDate(
            @Param("apartmentNumber") String apartmentNumber,
            @Param("billType") String billType,
            @Param("status") BillStatus status,
            @Param("dueDate") LocalDate dueDate);
    
    @Query("SELECT b FROM Bill b WHERE b.apartmentNumber = :apartmentNumber AND b.billType = :billType AND b.status = :status AND b.dueDate = :dueDate AND b.amount = :amount")
    List<Bill> findByApartmentNumberAndBillTypeAndStatusAndDueDateAndAmount(
            @Param("apartmentNumber") String apartmentNumber,
            @Param("billType") String billType,
            @Param("status") BillStatus status,
            @Param("dueDate") LocalDate dueDate,
            @Param("amount") Double amount);
    
    @Query("SELECT b FROM Bill b WHERE b.apartmentNumber = :apartmentNumber AND b.billType = :billType AND b.status = :status AND b.dueDate = :dueDate AND b.amount = :amount AND b.description = :description")
    List<Bill> findByApartmentNumberAndBillTypeAndStatusAndDueDateAndAmountAndDescription(
            @Param("apartmentNumber") String apartmentNumber,
            @Param("billType") String billType,
            @Param("status") BillStatus status,
            @Param("dueDate") LocalDate dueDate,
            @Param("amount") Double amount,
            @Param("description") String description);

    List<Bill> findByApartmentNumberContainingIgnoreCase(String apartmentNumber);
    List<Bill> findByDescriptionContainingIgnoreCase(String description);
    List<Bill> findByAmountGreaterThanEqual(Double minAmount);
    List<Bill> findByAmountLessThanEqual(Double maxAmount);
    List<Bill> findByBillTypeIn(List<BillType> billTypes);
    List<Bill> findByDueDateGreaterThanEqual(LocalDate fromDueDate);
    List<Bill> findByDueDateLessThanEqual(LocalDate toDueDate);
    List<Bill> findByStatusIn(List<BillStatus> statuses);
    
    @Query("SELECT b FROM Bill b WHERE " +
           "(:apartmentNumber IS NULL OR LOWER(b.apartmentNumber) LIKE LOWER(CONCAT('%', :apartmentNumber, '%'))) AND " +
           "(:description IS NULL OR LOWER(b.description) LIKE LOWER(CONCAT('%', :description, '%'))) AND " +
           "(:minAmount IS NULL OR b.amount >= :minAmount) AND " +
           "(:maxAmount IS NULL OR b.amount <= :maxAmount) AND " +
           "(:fromDueDate IS NULL OR b.dueDate >= :fromDueDate) AND " +
           "(:toDueDate IS NULL OR b.dueDate <= :toDueDate)")
    List<Bill> findByFilters(
        @Param("apartmentNumber") String apartmentNumber,
        @Param("description") String description,
        @Param("minAmount") Double minAmount,
        @Param("maxAmount") Double maxAmount,
        @Param("fromDueDate") LocalDate fromDueDate,
        @Param("toDueDate") LocalDate toDueDate
    );
    
    @Query("SELECT b FROM Bill b WHERE b.dueDate < :dueDate AND b.status = :status AND b.campaignId IS NULL")
    List<Bill> findBillsWithDueDateApproaching(@Param("dueDate") LocalDate dueDate, @Param("status") BillStatus status);

    @Query(value = """
            SELECT b.id FROM bills b
            JOIN fee_campaigns c ON c.id = b.campaign_id
            WHERE b.household_id = :householdId
              AND (LAST_DAY(c.billing_month) < :newStart
                   OR (b.calculation_basis = 'AREA' AND c.billing_month < :newStart)
                   OR (:newEnd IS NOT NULL AND c.billing_month >= :newEnd))
            ORDER BY b.id LIMIT 1 FOR UPDATE
            """, nativeQuery = true)
    List<Long> lockConflictingForHousehold(long householdId, LocalDate newStart, LocalDate newEnd);

    @Query("""
            select count(b) > 0 from Bill b join FeeCampaign c on c.id = b.campaignId
            where b.householdId = :householdId and c.feeTypeCode = :feeTypeCode
              and c.billingMonth >= :newEnd and (:previousEnd is null or c.billingMonth < :previousEnd)
            """)
    boolean hasParkingSnapshotAtAffectedCutoff(Long householdId, String feeTypeCode, LocalDate newEnd,
                                               LocalDate previousEnd);
}
