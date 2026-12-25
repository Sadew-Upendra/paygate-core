package com.paygate.vault.service;

import com.paygate.common.contract.DetokenizeResponse;
import com.paygate.vault.config.VaultProperties;
import com.paygate.vault.crypto.EnvelopeCipher;
import com.paygate.vault.domain.StoredCard;
import com.paygate.vault.error.ApiException;
import com.paygate.vault.repository.CardRepository;
import com.paygate.vault.web.dto.Dtos.CreateTokenRequest;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TokenService {

    private static final Logger log = LoggerFactory.getLogger(TokenService.class);
    private static final String ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789";

    private final CardRepository cards;
    private final EnvelopeCipher cipher;
    private final VaultProperties props;
    private final SecureRandom random = new SecureRandom();

    @Transactional
    public StoredCard create(UUID merchantId, CreateTokenRequest req) {
        String pan = req.number().replaceAll("[\\s-]", "");
        if (!pan.matches("\\d{12,19}") || !luhnValid(pan)) {
            throw ApiException.badRequest("invalid_card_number", "The card number is not valid.");
        }
        if (!props.allowedTestCards().contains(pan)) {
            throw ApiException.badRequest("test_cards_only",
                    "This sandbox accepts test cards only, for example 4242 4242 4242 4242. Never send real card numbers.");
        }
        if (YearMonth.of(req.expYear(), req.expMonth()).isBefore(YearMonth.now(ZoneOffset.UTC))) {
            throw ApiException.badRequest("invalid_expiry", "The card has expired.");
        }

        String id = "tok_" + randomId(24);
        EnvelopeCipher.Sealed sealed = cipher.seal(pan, merchantId + ":" + id);
        // The CVC is validated by the DTO but deliberately never stored.
        return cards.save(StoredCard.create(id, merchantId, brand(pan), pan.substring(pan.length() - 4),
                req.expMonth(), req.expYear(), fingerprint(pan), sealed));
    }

    @Transactional(readOnly = true)
    public StoredCard get(UUID merchantId, String tokenId) {
        return cards.findByIdAndMerchantId(tokenId, merchantId)
                .orElseThrow(() -> ApiException.notFound("Token not found."));
    }

    @Transactional
    public void delete(UUID merchantId, String tokenId) {
        if (cards.deleteByIdAndMerchantId(tokenId, merchantId) == 0) {
            throw ApiException.notFound("Token not found.");
        }
    }

    @Transactional(readOnly = true)
    public DetokenizeResponse detokenize(UUID merchantId, String tokenId) {
        StoredCard card = get(merchantId, tokenId);
        String pan = cipher.open(card.toSealed(), merchantId + ":" + tokenId);
        log.info("detokenized token={} merchant={}", tokenId, merchantId);   // audit line, never the PAN
        return new DetokenizeResponse(pan, card.getExpMonth(), card.getExpYear(), card.getBrand());
    }

    static boolean luhnValid(String digits) {
        int sum = 0;
        boolean doubleIt = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int n = digits.charAt(i) - '0';
            if (doubleIt) {
                n *= 2;
                if (n > 9) n -= 9;
            }
            sum += n;
            doubleIt = !doubleIt;
        }
        return sum % 10 == 0;
    }

    static String brand(String pan) {
        if (pan.startsWith("4")) return "visa";
        if (pan.matches("^(5[1-5]|2[2-7]).*")) return "mastercard";
        if (pan.startsWith("34") || pan.startsWith("37")) return "amex";
        return "unknown";
    }

    private String fingerprint(String pan) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(props.fingerprintKey().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(pan.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC unavailable", e);
        }
    }

    private String randomId(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}