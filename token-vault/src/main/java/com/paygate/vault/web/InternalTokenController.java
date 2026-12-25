package com.paygate.vault.web;

import com.paygate.common.contract.DetokenizeRequest;
import com.paygate.common.contract.DetokenizeResponse;
import com.paygate.vault.service.TokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Internal only: no gateway route exists for /internal. */
@RestController
@RequestMapping("/internal/tokens")
@RequiredArgsConstructor
public class InternalTokenController {

    private final TokenService service;

    @PostMapping("/detokenize")
    public DetokenizeResponse detokenize(@RequestBody DetokenizeRequest request) {
        return service.detokenize(request.merchantId(), request.token());
    }
}