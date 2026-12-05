package com.example.demo.controller;

import com.example.demo.dto.BillIssuanceDtos.IssueBillResult;
import com.example.demo.dto.FeeContributionDtos.AddParticipantRequest;
import com.example.demo.dto.FeeContributionDtos.AddParticipantsRequest;
import com.example.demo.dto.FeeContributionDtos.AddParticipantsResult;
import com.example.demo.dto.FeeContributionDtos.Overview;
import com.example.demo.dto.FeeContributionDtos.ParticipantOption;
import com.example.demo.service.FeeContributionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/fee-campaigns/{campaignId}")
public class AdminFeeContributionController {
    private final FeeContributionService contributions;

    public AdminFeeContributionController(FeeContributionService contributions) {
        this.contributions = contributions;
    }

    @GetMapping("/contributions")
    public Overview overview(@PathVariable long campaignId) {
        return contributions.getOverview(campaignId);
    }

    @GetMapping("/participant-options")
    public List<ParticipantOption> participantOptions(
            @PathVariable long campaignId,
            @RequestParam(required = false) String q
    ) {
        return contributions.participantOptions(campaignId, q);
    }

    @PostMapping("/participants")
    public IssueBillResult addParticipant(
            @PathVariable long campaignId,
            @Valid @RequestBody AddParticipantRequest request
    ) {
        return contributions.addParticipant(campaignId, request);
    }

    @PostMapping("/participants/batch")
    public AddParticipantsResult addParticipants(
            @PathVariable long campaignId,
            @Valid @RequestBody AddParticipantsRequest request
    ) {
        return contributions.addParticipants(campaignId, request);
    }
}
