package com.paygate.ledger.web;

import com.paygate.common.ApiHeaders;
import com.paygate.ledger.service.ReportService;
import com.paygate.ledger.web.dto.Dtos.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/v1/ledger")
@RequiredArgsConstructor
public class LedgerController {

    private final ReportService reports;

    @GetMapping("/balance")
    public BalanceResponse balance(@RequestHeader(ApiHeaders.MERCHANT_ID) UUID merchantId,
                                   @RequestParam(defaultValue = "USD") String currency) {
        return reports.balance(merchantId, currency);
    }

    @GetMapping("/entries")
    public ListResponse<EntryResponse> entries(@RequestHeader(ApiHeaders.MERCHANT_ID) UUID merchantId,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        return reports.entries(merchantId, page, size);
    }
}