package com.paygate.common.contract;

public record DetokenizeResponse(String pan, int expMonth, int expYear, String brand) {
    /** Never let the card number reach a log line. */
    @Override
    public String toString() {
        return "DetokenizeResponse[brand=" + brand + ", pan=***]";
    }
}