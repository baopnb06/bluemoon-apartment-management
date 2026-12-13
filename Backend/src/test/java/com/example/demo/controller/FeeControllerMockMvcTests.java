package com.example.demo.controller;

import com.example.demo.dto.FeeCampaignDtos.Listing;
import com.example.demo.dto.FeeCampaignDtos.Summary;
import com.example.demo.dto.FeeTypeDtos;
import com.example.demo.enums.CalculationBasis;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.FeeObligation;
import com.example.demo.service.FeeCampaignService;
import com.example.demo.service.FeeCampaignIssuanceService;
import com.example.demo.service.FeeTypeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FeeControllerMockMvcTests {
    private FeeTypeService feeTypeService;
    private FeeCampaignService campaignService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        feeTypeService = mock(FeeTypeService.class);
        campaignService = mock(FeeCampaignService.class);
        mvc = MockMvcBuilders
                .standaloneSetup(
                        new AdminFeeTypeController(feeTypeService),
                        new AdminFeeCampaignController(campaignService, mock(FeeCampaignIssuanceService.class))
                )
                .setControllerAdvice(new FeeExceptionHandler())
                .build();
    }

    @Test
    void listsFeeTypesAndMapsConflictToProblemDetail() throws Exception {
        when(feeTypeService.list(null, null, null)).thenReturn(List.of(
                new FeeTypeDtos.Detail(
                        "SERVICE", "Service fee", FeeObligation.MANDATORY, CalculationBasis.AREA, null, true, 1L, null
                )
        ));

        mvc.perform(get("/api/admin/fee-types"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("SERVICE"))
                .andExpect(jsonPath("$[0].createdByUserId").value("1"));

        when(feeTypeService.create(any(), any()))
                .thenThrow(new ResponseStatusException(CONFLICT, "Mã loại phí đã tồn tại."));

        mvc.perform(post("/api/admin/fee-types")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "SERVICE",
                                  "name": "Duplicate",
                                  "obligation": "MANDATORY",
                                  "calculationBasis": "AREA"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Mã loại phí đã tồn tại."));
    }

    @Test
    void serializesCampaignIdAsStringAndValidatesBillingMonthQuery() throws Exception {
        Summary summary = new Summary(
                9007199254740993L,
                "SERVICE",
                "Service fee",
                "SVC-2026-12",
                "Service Dec 2026",
                YearMonth.of(2026, 12),
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 31),
                LocalDate.of(2026, 12, 15),
                FeeObligation.MANDATORY,
                CalculationBasis.AREA,
                new BigDecimal("10000"),
                null,
                FeeCampaignStatus.DRAFT,
                null,
                0L,
                BigDecimal.ZERO,
                null,
                null
        );
        when(campaignService.list(eq(YearMonth.of(2026, 12)), any(), any(), any(), any(), eq(null), eq(0), eq(20)))
                .thenReturn(new Listing(List.of(summary), 0, 1, 1L));

        mvc.perform(get("/api/admin/fee-campaigns").param("billingMonth", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value("9007199254740993"))
                .andExpect(jsonPath("$.items[0].billingMonth").value("2026-12"));

        mvc.perform(get("/api/admin/fee-campaigns").param("billingMonth", "2026-13"))
                .andExpect(status().isBadRequest());
    }
}
