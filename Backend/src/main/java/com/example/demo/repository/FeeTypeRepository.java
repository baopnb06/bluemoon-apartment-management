package com.example.demo.repository;

import com.example.demo.entity.FeeType;
import com.example.demo.enums.CalculationBasis;
import com.example.demo.enums.FeeObligation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface FeeTypeRepository extends JpaRepository<FeeType, String> {
    @Modifying
    @Query(value = """
            INSERT INTO fee_types (code, name, obligation, calculation_basis, is_active, created_by_user_id)
            VALUES (:code, :name, 'MANDATORY', 'PROVIDER_AMOUNT', 1, :actorId)
            ON DUPLICATE KEY UPDATE code = fee_types.code
            """, nativeQuery = true)
    void ensureApartmentChargeType(String code, String name, Long actorId);

    @Query("""
            SELECT ft FROM FeeType ft
            WHERE (:active IS NULL OR ft.active = :active)
              AND (:obligation IS NULL OR ft.obligation = :obligation)
              AND (:calculationBasis IS NULL OR ft.calculationBasis = :calculationBasis)
            ORDER BY ft.code ASC
            """)
    List<FeeType> search(
            @Param("active") Boolean active,
            @Param("obligation") FeeObligation obligation,
            @Param("calculationBasis") CalculationBasis calculationBasis
    );
}
