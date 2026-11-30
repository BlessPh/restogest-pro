package com.restogest.backend.common.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class MoneyPolicyTest {
    @Test
    void truncatesWithoutRounding() {
        assertThat(MoneyPolicy.truncate(new BigDecimal("12.349"))).isEqualByComparingTo("12.34");
        assertThat(MoneyPolicy.truncate(new BigDecimal("12.999"))).isEqualByComparingTo("12.99");
    }

    @Test
    void convertsThenTruncates() {
        assertThat(MoneyPolicy.convert(new BigDecimal("21.00"), new BigDecimal("2500")))
            .isEqualByComparingTo("52500.00");
    }

    @Test
    void rejectsInvalidValues() {
        assertThatThrownBy(() -> MoneyPolicy.convert(new BigDecimal("1"), BigDecimal.ZERO))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
