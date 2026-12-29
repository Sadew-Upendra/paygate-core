package com.paygate.ledger.service;

import com.paygate.ledger.domain.AccountType;
import com.paygate.ledger.domain.Direction;

import java.util.ArrayList;
import java.util.List;

/** Pure accounting rules: no database, easy to test. */
public final class PostingRules {

    public record Line(String accountCode, AccountType type, boolean merchantScoped,
                       Direction direction, long amount) {}

    public static final String ACQUIRER_RECEIVABLE = "ACQUIRER_RECEIVABLE";
    public static final String MERCHANT_PAYABLE = "MERCHANT_PAYABLE";
    public static final String PLATFORM_FEE_REVENUE = "PLATFORM_FEE_REVENUE";

    private PostingRules() {}

    /** Percentage fee (basis points, rounded half-up) plus a fixed fee, never more than the amount itself. */
    public static long fee(long amount, int feeBps, long fixedFee) {
        long fee = (amount * feeBps + 5000) / 10_000 + fixedFee;
        return Math.min(fee, amount);
    }

    public static List<Line> capture(long amount, long fee) {
        List<Line> lines = new ArrayList<>();
        lines.add(new Line(ACQUIRER_RECEIVABLE, AccountType.ASSET, false, Direction.DEBIT, amount));
        if (amount - fee > 0) {
            lines.add(new Line(MERCHANT_PAYABLE, AccountType.LIABILITY, true, Direction.CREDIT, amount - fee));
        }
        if (fee > 0) {
            lines.add(new Line(PLATFORM_FEE_REVENUE, AccountType.REVENUE, false, Direction.CREDIT, fee));
        }
        return lines;
    }

    public static List<Line> refund(long amount) {
        return List.of(
                new Line(MERCHANT_PAYABLE, AccountType.LIABILITY, true, Direction.DEBIT, amount),
                new Line(ACQUIRER_RECEIVABLE, AccountType.ASSET, false, Direction.CREDIT, amount));
    }
}
