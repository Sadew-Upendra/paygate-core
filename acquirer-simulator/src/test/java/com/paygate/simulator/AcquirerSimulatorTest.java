package com.paygate.simulator;

import com.paygate.common.contract.AuthorizeRequest;
import com.paygate.common.contract.AuthorizeResponse;
import com.paygate.common.contract.DetokenizeResponse;
import com.paygate.simulator.config.SimulatorProperties;
import com.paygate.simulator.service.AcquirerSimulator;
import com.paygate.simulator.vault.TokenNotFoundException;
import com.paygate.simulator.vault.VaultClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AcquirerSimulatorTest {

    @Mock VaultClient vault;

    private final UUID merchant = UUID.randomUUID();
    private AcquirerSimulator simulator;

    @BeforeEach
    void setUp() {
        simulator = new AcquirerSimulator(vault, new SimulatorProperties(Duration.ofMillis(5)));
    }

    private AuthorizeResponse authorizeCard(String pan) {
        when(vault.detokenize("tok_x", merchant)).thenReturn(new DetokenizeResponse(pan, 12, 2099, "visa"));
        return simulator.authorize(new AuthorizeRequest("tok_x", merchant, 1000, "USD"));
    }

    @Test
    void approvesNormalTestCard() {
        AuthorizeResponse r = authorizeCard("4242424242424242");
        assertTrue(r.approved());
        assertTrue(r.reference().startsWith("acq_"));
    }

    @Test
    void declinesKnownBadCards() {
        assertEquals("card_declined", authorizeCard("4000000000000002").declineCode());
    }

    @Test
    void insufficientFundsCard() {
        assertEquals("insufficient_funds", authorizeCard("4000000000009995").declineCode());
    }

    @Test
    void unknownTokenIsDeclined() {
        when(vault.detokenize("tok_x", merchant)).thenThrow(new TokenNotFoundException());
        AuthorizeResponse r = simulator.authorize(new AuthorizeRequest("tok_x", merchant, 1000, "USD"));
        assertFalse(r.approved());
        assertEquals("invalid_payment_method", r.declineCode());
    }

    @Test
    void timeoutCardEventuallyApprovesLate() {
        assertTrue(authorizeCard("4000000000000341").approved());
    }
}