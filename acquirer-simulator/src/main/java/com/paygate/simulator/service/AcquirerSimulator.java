package com.paygate.simulator.service;

import com.paygate.common.contract.AuthorizeRequest;
import com.paygate.common.contract.AuthorizeResponse;
import com.paygate.common.contract.DetokenizeResponse;
import com.paygate.simulator.config.SimulatorProperties;
import com.paygate.simulator.vault.TokenNotFoundException;
import com.paygate.simulator.vault.VaultClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

/** Pretends to be the bank/card network. Behavior is decided by well-known test card numbers. */
@Service
public class AcquirerSimulator {

    private record Decline(String code, String message) {}

    private static final Logger log = LoggerFactory.getLogger(AcquirerSimulator.class);

    private static final String TIMEOUT_CARD = "4000000000000341";
    private static final Map<String, Decline> DECLINES = Map.of(
            "4000000000000002", new Decline("card_declined", "Your card was declined."),
            "4000000000009995", new Decline("insufficient_funds", "Your card has insufficient funds."),
            "4000000000000069", new Decline("expired_card", "Your card has expired."));

    private final VaultClient vault;
    private final SimulatorProperties props;

    public AcquirerSimulator(VaultClient vault, SimulatorProperties props) {
        this.vault = vault;
        this.props = props;
    }

    public AuthorizeResponse authorize(AuthorizeRequest request) {
        DetokenizeResponse card;
        try {
            card = vault.detokenize(request.token(), request.merchantId());
        } catch (TokenNotFoundException e) {
            return declined("invalid_payment_method", "Unknown or unusable payment method token.");
        }

        if (TIMEOUT_CARD.equals(card.pan())) {
            sleep(props.timeoutDelay());   // caller gives up long before this ends; we then approve "late"
        }
        if (YearMonth.of(card.expYear(), card.expMonth()).isBefore(YearMonth.now(ZoneOffset.UTC))) {
            return declined("expired_card", "Your card has expired.");
        }
        Decline decline = DECLINES.get(card.pan());
        if (decline != null) {
            return declined(decline.code(), decline.message());
        }
        String reference = "acq_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        log.info("approved token={} amount={} {} ref={}", request.token(), request.amount(), request.currency(), reference);
        return new AuthorizeResponse(true, reference, null, null);
    }

    private AuthorizeResponse declined(String code, String message) {
        return new AuthorizeResponse(false, null, code, message);
    }

    private void sleep(Duration duration) {
        try {
            Thread.sleep(duration.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}