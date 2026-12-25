package com.paygate.vault.web;

import com.paygate.common.ApiHeaders;
import com.paygate.vault.service.TokenService;
import com.paygate.vault.web.dto.Dtos.CreateTokenRequest;
import com.paygate.vault.web.dto.Dtos.TokenResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/v1/tokens")
@RequiredArgsConstructor
public class TokenController {

    private final TokenService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TokenResponse create(@RequestHeader(ApiHeaders.MERCHANT_ID) UUID merchantId,
                                @Valid @RequestBody CreateTokenRequest request) {
        return TokenResponse.from(service.create(merchantId, request));
    }

    @GetMapping("/{id}")
    public TokenResponse get(@RequestHeader(ApiHeaders.MERCHANT_ID) UUID merchantId, @PathVariable String id) {
        return TokenResponse.from(service.get(merchantId, id));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@RequestHeader(ApiHeaders.MERCHANT_ID) UUID merchantId, @PathVariable String id) {
        service.delete(merchantId, id);
    }
}