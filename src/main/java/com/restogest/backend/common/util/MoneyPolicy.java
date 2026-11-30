package com.restogest.backend.common.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class MoneyPolicy {
    public static final int SCALE = 2;

    private MoneyPolicy() {}

    public static BigDecimal truncate(BigDecimal value) {
        if (value == null) throw new IllegalArgumentException("Le montant est obligatoire");
        return value.setScale(SCALE, RoundingMode.DOWN);
    }

    public static BigDecimal convert(BigDecimal amount, BigDecimal rate) {
        if (amount == null || rate == null || amount.signum() < 0 || rate.signum() <= 0) {
            throw new IllegalArgumentException("Montant ou taux invalide");
        }
        return truncate(amount.multiply(rate));
    }
}

