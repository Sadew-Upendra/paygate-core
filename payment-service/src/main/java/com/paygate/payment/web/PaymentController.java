package com.paygate.payment.web;

import com.paygate.common.ApiHeaders;
import com.paygate.payment.domain.Payment;
import com.paygate.payment.idempotency.IdempotencyService;
import com.paygate.payment.service.PaymentService;
import com.paygate.payment.web.dto.Dtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/payments")
@RequiredArgsConstructor
public class PaymentController {

    private static final String IDEMPOTENCY_KEY = "Idempotency-Key";

    private final PaymentService payments;
    private final IdempotencyService idempotency;

    @PostMapping
    public ResponseEntity<PaymentResponse> create(
            @RequestHeader(ApiHeaders.MERCHANT_ID) UUID merchantId,
            @RequestHeader(value = IDEMPOTENCY_KEY, required = false) String keyHeader,
            @Valid @RequestBody CreatePaymentRequest request) {
        String key = idempotency.requireKey(keyHeader);
        var result = idempotency.execute(merchantId, key, idempotency.fingerprint("create", request), 201,
                PaymentResponse.class,
                () -> PaymentResponse.from(payments.create(merchantId, key, request)));
        return respond(result);
    }

    @PostMapping("/{id}/capture")
    public ResponseEntity<PaymentResponse> capture(
            @RequestHeader(ApiHeaders.MERCHANT_ID) UUID merchantId,
            @RequestHeader(value = IDEMPOTENCY_KEY, required = false) String keyHeader,
            @PathVariable UUID id) {
        String key = idempotency.optionalKey(keyHeader);
        var result = idempotency.execute(merchantId, key, idempotency.fingerprint("capture", id), 200,
                PaymentResponse.class,
                () -> PaymentResponse.from(payments.capture(merchantId, id)));
        return respond(result);
    }

    @PostMapping("/{id}/void")
    public ResponseEntity<PaymentResponse> voidPayment(
            @RequestHeader(ApiHeaders.MERCHANT_ID) UUID merchantId,
            @RequestHeader(value = IDEMPOTENCY_KEY, required = false) String keyHeader,
            @PathVariable UUID id) {
        String key = idempotency.optionalKey(keyHeader);
        var result = idempotency.execute(merchantId, key, idempotency.fingerprint("void", id), 200,
                PaymentResponse.class,
                () -> PaymentResponse.from(payments.voidPayment(merchantId, id)));
        return respond(result);
    }

    @GetMapping("/{id}")
    public PaymentResponse get(@RequestHeader(ApiHeaders.MERCHANT_ID) UUID merchantId, @PathVariable UUID id) {
        return PaymentResponse.from(payments.get(merchantId, id));
    }

    @GetMapping("/{id}/events")
    public List<PaymentEventResponse> events(@RequestHeader(ApiHeaders.MERCHANT_ID) UUID merchantId,
                                             @PathVariable UUID id) {
        return payments.events(merchantId, id).stream().map(PaymentEventResponse::from).toList();
    }

    @GetMapping
    public ListResponse<PaymentResponse> list(@RequestHeader(ApiHeaders.MERCHANT_ID) UUID merchantId,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size) {
        Page<Payment> result = payments.list(merchantId, page, size);
        List<PaymentResponse> data = result.getContent().stream().map(PaymentResponse::from).toList();
        return new ListResponse<>(data, result.getNumber(), result.getSize(), result.getTotalElements());
    }

    private ResponseEntity<PaymentResponse> respond(IdempotencyService.Result<PaymentResponse> result) {
        ResponseEntity.BodyBuilder builder = ResponseEntity.status(result.status());
        if (result.replayed()) {
            builder.header("Idempotent-Replayed", "true");
        }
        return builder.body(result.body());
    }
}