package com.example.demo.service;

import com.example.demo.dto.BillIssuanceDtos.IssueBillCommand;
import com.example.demo.dto.BillIssuanceDtos.IssueBillResult;

/**
 * Shared internal contract for issuing V3 bills atomically across FEE, VEH-03, and UTL-01.
 */
public interface BillIssuanceService {
    IssueBillResult issueBill(IssueBillCommand command);
}
