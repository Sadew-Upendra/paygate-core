package com.paygate.common.contract;

public record AuthorizeResponse(boolean approved, String reference, String declineCode, String declineMessage) {}