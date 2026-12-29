package com.paygate.ledger.web;

import com.paygate.common.ApiHeaders;
import com.paygate.ledger.service.ReportService;
import com.paygate.ledger.web.dto.Dtos.SettlementReport;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/v1/settlements")
@RequiredArgsConstructor
public class SettlementController {

    private final ReportService reports;

    @GetMapping
    public SettlementReport report(@RequestHeader(ApiHeaders.MERCHANT_ID) UUID merchantId,
                                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                   @RequestParam(defaultValue = "USD") String currency) {
        return reports.settlement(merchantId, currency, from, to);
    }

    @GetMapping("/report.csv")
    public ResponseEntity<String> csv(@RequestHeader(ApiHeaders.MERCHANT_ID) UUID merchantId,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                      @RequestParam(defaultValue = "USD") String currency) {
        SettlementReport report = reports.settlement(merchantId, currency, from, to);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"settlement-" + report.from() + "_" + report.to() + ".csv\"")
                .body(reports.toCsv(report));
    }
}