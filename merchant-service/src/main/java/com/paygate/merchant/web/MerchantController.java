package com.paygate.merchant.web;

import com.paygate.common.ApiHeaders;
import com.paygate.merchant.service.MerchantService;
import com.paygate.merchant.web.dto.Dtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/v1/merchants")
@RequiredArgsConstructor
public class MerchantController {

    private final MerchantService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OnboardingResponse onboard(@Valid @RequestBody CreateMerchantRequest request) {
        MerchantService.Onboarded result = service.onboard(request);
        return new OnboardingResponse(
                MerchantResponse.from(result.merchant()),
                ApiKeySecretResponse.of(result.firstKey().key(), result.firstKey().secret()));
    }

    @GetMapping("/me")
    public MerchantResponse me(@RequestHeader(ApiHeaders.MERCHANT_ID) UUID merchantId) {
        return MerchantResponse.from(service.get(merchantId));
    }
}