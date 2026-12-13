package com.mycompany.freelancemanager;

import java.math.BigDecimal;

// BigDecimal avoids the rounding errors that double causes with money
public record Project(int id, String clientName, String title, BigDecimal hourlyRate) {
}
