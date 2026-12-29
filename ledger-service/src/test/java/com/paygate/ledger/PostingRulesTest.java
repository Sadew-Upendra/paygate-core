package com.paygate.ledger;

import com.paygate.ledger.domain.Direction;
import com.paygate.ledger.service.PostingRules;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PostingRulesTest {

    private long total(List<PostingRules.Line> lines, Direction direction) {
        return lines.stream().filter(l -> l.direction() == direction).mapToLong(PostingRules.Line::amount).sum();
    }

    @Test
    void feeIsPercentagePlusFixed() {
        assertEquals(320, PostingRules.fee(10_000, 290, 30));   // 290.5 floors to 290, plus 30
    }

    @Test
    void feeNeverExceedsAmount() {
        assertEquals(20, PostingRules.fee(20, 290, 30));
    }

    @Test
    void captureSplitsIntoReceivablePayableAndFee() {
        List<PostingRules.Line> lines = PostingRules.capture(10_000, 320);
        assertEquals(3, lines.size());
        assertEquals(10_000, total(lines, Direction.DEBIT));
        assertEquals(10_000, total(lines, Direction.CREDIT));
    }

    @Test
    void tinyCaptureSkipsZeroLines() {
        List<PostingRules.Line> lines = PostingRules.capture(20, 20);   // fee eats everything
        assertEquals(2, lines.size());
        assertEquals(total(lines, Direction.DEBIT), total(lines, Direction.CREDIT));
    }

    @Test
    void everyEntryBalancesForManyAmounts() {
        for (long amount = 1; amount <= 5_000; amount += 7) {
            List<PostingRules.Line> capture = PostingRules.capture(amount, PostingRules.fee(amount, 290, 30));
            assertEquals(total(capture, Direction.DEBIT), total(capture, Direction.CREDIT));
            List<PostingRules.Line> refund = PostingRules.refund(amount);
            assertEquals(total(refund, Direction.DEBIT), total(refund, Direction.CREDIT));
        }
    }
}
