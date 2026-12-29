package com.paygate.common.contract;

import java.util.UUID;

public record LedgerPostResponse(UUID entryId, String reference) {}