package com.mycompany.freelancemanager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

public record TimeEntry(String project, BigDecimal rate, Instant started,
        long seconds, boolean running) {

    // Multiply before dividing so rounding happens only once, to cents
    public BigDecimal earned() {
        return rate.multiply(BigDecimal.valueOf(seconds))
                .divide(BigDecimal.valueOf(3600), 2, RoundingMode.HALF_UP);
    }

    public String duration() {
        return String.format("%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
    }
}
