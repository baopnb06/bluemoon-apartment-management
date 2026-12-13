package com.example.demo.controller;

import com.example.demo.dto.FeeCampaignDtos.CreateRequest;
import com.example.demo.dto.FeeCampaignDtos.BatchCreateRequest;
import com.example.demo.service.BulkRows;
import com.example.demo.service.ParkingFeeRates;
import java.math.BigDecimal;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.ExceptionHandler;
import java.util.List;
import com.example.demo.dto.FeeCampaignDtos.Detail;
import com.example.demo.dto.FeeCampaignDtos.IssueRequest;
import com.example.demo.dto.FeeCampaignDtos.IssueResult;
import com.example.demo.dto.FeeCampaignDtos.Listing;
import com.example.demo.dto.FeeCampaignDtos.Preview;
import com.example.demo.dto.FeeCampaignDtos.StatusTransitionRequest;
import com.example.demo.dto.FeeCampaignDtos.Summary;
import com.example.demo.dto.FeeCampaignDtos.UpdateRequest;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.FeeObligation;
import com.example.demo.security.AccountPrincipal;
import com.example.demo.service.FeeCampaignService;
import com.example.demo.service.FeeCampaignIssuanceService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.time.YearMonth;

@RestController
@RequestMapping("/api/admin/fee-campaigns")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class AdminFeeCampaignController {
    private final FeeCampaignService campaigns;
    private final FeeCampaignIssuanceService issuance;

    public AdminFeeCampaignController(FeeCampaignService campaigns, FeeCampaignIssuanceService issuance) {
        this.campaigns = campaigns;
        this.issuance = issuance;
    }

    @GetMapping
    public Listing list(
            @RequestParam(required = false) YearMonth billingMonth,
            @RequestParam(required = false) String feeTypeCode,
            @RequestParam(required = false) FeeCampaignStatus status,
            @RequestParam(required = false) FeeObligation obligation,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Boolean internal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return campaigns.list(billingMonth, feeTypeCode, status, obligation, q, internal, page, size);
    }

    @GetMapping("/manual-types")
    public List<ManualType> manualTypes() {
        return campaigns.manualTypes().stream().map(type -> new ManualType(type.getCode(), type.getName(),
                type.getObligation(), type.getCalculationBasis(), ParkingFeeRates.unitPrice(type.getCode()))).toList();
    }

    public record ManualType(String code, String name, FeeObligation obligation,
                             com.example.demo.enums.CalculationBasis calculationBasis, BigDecimal fixedUnitPrice) {}

    @PostMapping("/batch")
    public ResponseEntity<List<Summary>> createMany(@Valid @RequestBody BatchCreateRequest request,
                                                   Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED).body(campaigns.createMany(request.items(), actorId(authentication)));
    }

    @ExceptionHandler(BulkRows.Invalid.class)
    ProblemDetail invalidBatch(BulkRows.Invalid error) {
        var first = error.errors().get(0);
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY,
                "Không tạo đợt thu nào. Dòng " + first.row() + ": " + first.message());
    }

    @GetMapping("/{id}")
    public Detail get(@PathVariable long id) {
        return campaigns.get(id);
    }

    @PostMapping
    public ResponseEntity<Summary> create(
            @Valid @RequestBody CreateRequest request,
            Authentication authentication
    ) {
        Summary created = campaigns.create(request, actorId(authentication));
        var location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    private static Long actorId(Authentication authentication) {
        return authentication != null && authentication.getPrincipal() instanceof AccountPrincipal principal
                ? principal.userId() : null;
    }

    @PutMapping("/{id}")
    public Summary update(@PathVariable long id, @Valid @RequestBody UpdateRequest request) {
        return campaigns.update(id, request);
    }

    @PostMapping("/{id}/status")
    public Summary transitionStatus(
            @PathVariable long id,
            @Valid @RequestBody StatusTransitionRequest request
    ) {
        return campaigns.transitionStatus(id, request.status());
    }

    @GetMapping("/{id}/preview")
    public Preview preview(@PathVariable long id) {
        return issuance.preview(id);
    }

    @PostMapping("/{id}/issue")
    public IssueResult issue(@PathVariable long id, @Valid @RequestBody IssueRequest request) {
        return issuance.issue(id, request);
    }
}
