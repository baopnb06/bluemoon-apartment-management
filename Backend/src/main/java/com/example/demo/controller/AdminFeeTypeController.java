package com.example.demo.controller;

import com.example.demo.dto.FeeTypeDtos.CreateRequest;
import com.example.demo.dto.FeeTypeDtos.Detail;
import com.example.demo.dto.FeeTypeDtos.UpdateRequest;
import com.example.demo.enums.CalculationBasis;
import com.example.demo.enums.FeeObligation;
import com.example.demo.security.AccountPrincipal;
import com.example.demo.service.FeeTypeService;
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

import java.util.List;

@RestController
@RequestMapping("/api/admin/fee-types")
public class AdminFeeTypeController {
    private final FeeTypeService feeTypes;

    public AdminFeeTypeController(FeeTypeService feeTypes) {
        this.feeTypes = feeTypes;
    }

    @GetMapping
    public List<Detail> list(
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) FeeObligation obligation,
            @RequestParam(required = false) CalculationBasis calculationBasis
    ) {
        return feeTypes.list(active, obligation, calculationBasis);
    }

    @GetMapping("/{code}")
    public Detail get(@PathVariable String code) {
        return feeTypes.get(code);
    }

    @PostMapping
    public ResponseEntity<Detail> create(
            @Valid @RequestBody CreateRequest request,
            Authentication authentication
    ) {
        Long actorUserId = authentication != null && authentication.getPrincipal() instanceof AccountPrincipal principal
                ? principal.userId()
                : null;
        Detail created = feeTypes.create(request, actorUserId);
        var location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{code}")
                .buildAndExpand(created.code())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{code}")
    public Detail update(@PathVariable String code, @Valid @RequestBody UpdateRequest request) {
        return feeTypes.update(code, request);
    }
}
