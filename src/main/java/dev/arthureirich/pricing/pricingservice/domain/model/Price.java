package dev.arthureirich.pricing.pricingservice.domain.model;

import java.math.BigDecimal;

public record Price(String symbol, String currency, BigDecimal value) {}
