package com.example.demo.controller;

import com.example.demo.dto.FeeCampaignDtos.CreateRequest;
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
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return campaigns.list(billingMonth, feeTypeCode, status, obligation, q, page, size);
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
        Long actorUserId = authentication != null && authentication.getPrincipal() instanceof AccountPrincipal principal
                ? principal.userId()
                : null;
        Summary created = campaigns.create(request, actorUserId);
        var location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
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
