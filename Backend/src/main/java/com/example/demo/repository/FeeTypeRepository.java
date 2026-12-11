package com.example.demo.repository;

import com.example.demo.entity.FeeType;
import com.example.demo.enums.CalculationBasis;
import com.example.demo.enums.FeeObligation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;

public interface FeeTypeRepository extends JpaRepository<FeeType, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT ft FROM FeeType ft WHERE ft.code = :code")
    Optional<FeeType> findLockedByCode(@Param("code") String code);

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
