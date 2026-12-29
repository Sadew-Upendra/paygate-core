package com.paygate.ledger.web;

import com.paygate.common.contract.LedgerPostRequest;
import com.paygate.common.contract.LedgerPostResponse;
import com.paygate.ledger.domain.JournalEntry;
import com.paygate.ledger.service.LedgerService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Internal only: no gateway route exists for /internal. */
@RestController
@RequestMapping("/internal/ledger")
@RequiredArgsConstructor
public class InternalLedgerController {

    private final LedgerService ledger;

    @PostMapping("/post")
    public LedgerPostResponse post(@RequestBody LedgerPostRequest request) {
        JournalEntry entry = ledger.post(request);
        return new LedgerPostResponse(entry.getId(), entry.getReference());
    }
}