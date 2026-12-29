package com.paygate.ledger.web.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class Dtos {
    private Dtos() {}

    public record BalanceResponse(String currency, long merchantPayable) {}

    public record LineResponse(String account, String direction, long amount) {}

    public record EntryResponse(UUID id, String reference, String type, UUID paymentId, String currency,
                                Instant createdAt, List<LineResponse> lines) {}

    public record ListResponse<T>(List<T> data, int page, int size, long total) {}

    public record SettlementRow(LocalDate date, long captures, long gross, long refunds, long refunded,
                                long fees, long net) {}

    public record SettlementReport(String currency, LocalDate from, LocalDate to, List<SettlementRow> days,
                                   long totalGross, long totalRefunded, long totalFees, long totalNet) {}
}
