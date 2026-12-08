package com.paygate.merchant.web;

import com.paygate.common.ApiHeaders;
import com.paygate.merchant.service.ApiKeyService;
import com.paygate.merchant.web.dto.Dtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/merchants/me/api-keys")
@RequiredArgsConstructor
public class ApiKeyController {

    private final ApiKeyService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiKeySecretResponse create(@RequestHeader(ApiHeaders.MERCHANT_ID) UUID merchantId,
                                       @Valid @RequestBody(required = false) CreateApiKeyRequest request) {
        String label = request == null ? null : request.label();
        ApiKeyService.CreatedKey created = service.create(merchantId, label);
        return ApiKeySecretResponse.of(created.key(), created.secret());
    }

    @GetMapping
    public List<ApiKeyResponse> list(@RequestHeader(ApiHeaders.MERCHANT_ID) UUID merchantId) {
        return service.list(merchantId).stream().map(ApiKeyResponse::from).toList();
    }

    @DeleteMapping("/{keyId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@RequestHeader(ApiHeaders.MERCHANT_ID) UUID merchantId, @PathVariable UUID keyId) {
        service.revoke(merchantId, keyId);
    }
}