package com.paygate.ledger.service;

import com.paygate.ledger.domain.Account;
import com.paygate.ledger.domain.JournalEntry;
import com.paygate.ledger.domain.JournalLine;
import com.paygate.ledger.error.ApiException;
import com.paygate.ledger.repository.AccountRepository;
import com.paygate.ledger.repository.JournalEntryRepository;
import com.paygate.ledger.web.dto.Dtos.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReportService {

    private static final String BALANCE_SQL = """
            SELECT COALESCE(SUM(CASE WHEN l.direction = 'CREDIT' THEN l.amount ELSE -l.amount END), 0)
              FROM journal_lines l JOIN accounts a ON a.id = l.account_id
             WHERE a.code = 'MERCHANT_PAYABLE' AND a.merchant_id = :merchantId AND a.currency = :currency
            """;

    private static final String SETTLEMENT_SQL = """
            SELECT (e.created_at AT TIME ZONE 'UTC')::date AS day,
                   COUNT(DISTINCT e.id) FILTER (WHERE e.type = 'CAPTURE') AS captures,
                   COALESCE(SUM(l.amount) FILTER (WHERE e.type = 'CAPTURE' AND a.code = 'ACQUIRER_RECEIVABLE'), 0) AS gross,
                   COUNT(DISTINCT e.id) FILTER (WHERE e.type = 'REFUND') AS refunds,
                   COALESCE(SUM(l.amount) FILTER (WHERE e.type = 'REFUND' AND a.code = 'ACQUIRER_RECEIVABLE'), 0) AS refunded,
                   COALESCE(SUM(l.amount) FILTER (WHERE e.type = 'CAPTURE' AND a.code = 'PLATFORM_FEE_REVENUE'), 0) AS fees
              FROM journal_entries e
              JOIN journal_lines l ON l.entry_id = e.id
              JOIN accounts a ON a.id = l.account_id
             WHERE e.merchant_id = :merchantId AND e.currency = :currency
               AND e.created_at >= :fromTs AND e.created_at < :toTs
             GROUP BY 1
             ORDER BY 1
            """;

    private final AccountRepository accounts;
    private final JournalEntryRepository entries;
    private final NamedParameterJdbcTemplate jdbc;

    public BalanceResponse balance(UUID merchantId, String currency) {
        String cur = normalizeCurrency(currency);
        Long value = jdbc.queryForObject(BALANCE_SQL,
                new MapSqlParameterSource("merchantId", merchantId).addValue("currency", cur), Long.class);
        return new BalanceResponse(cur, value == null ? 0 : value);
    }

    @Transactional(readOnly = true)
    public ListResponse<EntryResponse> entries(UUID merchantId, int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        Page<JournalEntry> result = entries.findByMerchantIdOrderByCreatedAtDesc(
                merchantId, PageRequest.of(Math.max(page, 0), safeSize));
        Set<UUID> accountIds = result.stream().flatMap(e -> e.getLines().stream())
                .map(JournalLine::getAccountId).collect(Collectors.toSet());
        Map<UUID, String> codes = accounts.findAllById(accountIds).stream()
                .collect(Collectors.toMap(Account::getId, Account::getCode));
        List<EntryResponse> data = result.stream().map(e -> new EntryResponse(
                e.getId(), e.getReference(), e.getType().name(), e.getPaymentId(), e.getCurrency(), e.getCreatedAt(),
                e.getLines().stream()
                        .map(l -> new LineResponse(codes.get(l.getAccountId()), l.getDirection().name(), l.getAmount()))
                        .toList())).toList();
        return new ListResponse<>(data, result.getNumber(), result.getSize(), result.getTotalElements());
    }

    public SettlementReport settlement(UUID merchantId, String currency, LocalDate from, LocalDate to) {
        String cur = normalizeCurrency(currency);
        LocalDate end = to == null ? LocalDate.now(ZoneOffset.UTC) : to;
        LocalDate start = from == null ? end.minusDays(29) : from;
        if (start.isAfter(end)) {
            throw ApiException.badRequest("invalid_range", "'from' must not be after 'to'.");
        }
        if (ChronoUnit.DAYS.between(start, end) > 366) {
            throw ApiException.badRequest("invalid_range", "The range can span at most 366 days.");
        }
        MapSqlParameterSource params = new MapSqlParameterSource("merchantId", merchantId)
                .addValue("currency", cur)
                .addValue("fromTs", start.atStartOfDay().atOffset(ZoneOffset.UTC))
                .addValue("toTs", (OffsetDateTime) end.plusDays(1).atStartOfDay().atOffset(ZoneOffset.UTC));

        List<SettlementRow> rows = jdbc.query(SETTLEMENT_SQL, params, (rs, i) -> {
            long gross = rs.getLong("gross");
            long fees = rs.getLong("fees");
            long refunded = rs.getLong("refunded");
            return new SettlementRow(rs.getObject("day", LocalDate.class), rs.getLong("captures"), gross,
                    rs.getLong("refunds"), refunded, fees, gross - fees - refunded);
        });
        return new SettlementReport(cur, start, end, rows,
                rows.stream().mapToLong(SettlementRow::gross).sum(),
                rows.stream().mapToLong(SettlementRow::refunded).sum(),
                rows.stream().mapToLong(SettlementRow::fees).sum(),
                rows.stream().mapToLong(SettlementRow::net).sum());
    }

    /** Amounts are in minor units. */
    public String toCsv(SettlementReport report) {
        StringBuilder sb = new StringBuilder("date,currency,captures,gross,refunds,refunded,fees,net\n");
        for (SettlementRow r : report.days()) {
            sb.append(r.date()).append(',').append(report.currency()).append(',')
                    .append(r.captures()).append(',').append(r.gross()).append(',')
                    .append(r.refunds()).append(',').append(r.refunded()).append(',')
                    .append(r.fees()).append(',').append(r.net()).append('\n');
        }
        return sb.toString();
    }

    private String normalizeCurrency(String currency) {
        String cur = currency == null ? "" : currency.toUpperCase();
        if (!cur.matches("[A-Z]{3}")) {
            throw ApiException.badRequest("invalid_currency", "currency must be a 3-letter code.");
        }
        return cur;
    }
}
