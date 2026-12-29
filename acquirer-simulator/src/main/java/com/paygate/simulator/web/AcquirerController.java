package com.paygate.simulator.web;

import com.paygate.common.contract.AuthorizeRequest;
import com.paygate.common.contract.AuthorizeResponse;
import com.paygate.common.contract.CaptureRequest;
import com.paygate.common.contract.VoidRequest;
import com.paygate.common.contract.RefundRequest;
import com.paygate.simulator.error.ApiException;
import com.paygate.simulator.service.AcquirerSimulator;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/acquirer")
public class AcquirerController {

    public record Ack(String reference, String status) {}

    private final AcquirerSimulator simulator;

    public AcquirerController(AcquirerSimulator simulator) {
        this.simulator = simulator;
    }

    @PostMapping("/authorize")
    public AuthorizeResponse authorize(@RequestBody AuthorizeRequest request) {
        if (request.token() == null || request.merchantId() == null || request.amount() <= 0) {
            throw ApiException.badRequest("invalid_request", "token, merchantId and a positive amount are required.");
        }
        return simulator.authorize(request);
    }

    /** Capture and void are idempotent and always succeed: the simulator keeps no state. */
    @PostMapping("/capture")
    public Ack capture(@RequestBody CaptureRequest request) {
        requireReference(request.reference());
        return new Ack(request.reference(), "captured");
    }

    @PostMapping("/void")
    public Ack voidAuthorization(@RequestBody VoidRequest request) {
        requireReference(request.reference());
        return new Ack(request.reference(), "voided");
    }

    @PostMapping("/refund")
    public Ack refund(@RequestBody RefundRequest request) {
        requireReference(request.reference());
        if (request.amount() <= 0) {
            throw ApiException.badRequest("invalid_request", "A positive amount is required.");
        }
        return new Ack(request.reference(), "refunded");
    }

    private void requireReference(String reference) {
        if (reference == null || reference.isBlank()) {
            throw ApiException.badRequest("invalid_request", "reference is required.");
        }
    }
}