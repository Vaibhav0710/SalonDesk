package dev.vaibhavjain.salondesk.platform.money;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class PaiseTest {

    @Test
    void convertsRupeesToPaise() {
        assertThat(Paise.ofRupees(new BigDecimal("499.50"))).isEqualTo(new Paise(49950));
    }

    @Test
    void acceptsWholeRupees() {
        assertThat(Paise.ofRupees(new BigDecimal("300"))).isEqualTo(new Paise(30000));
    }

    @Test
    void rejectsNegativeAmount() {
        assertThatThrownBy(() -> new Paise(-1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsMoreThanTwoDecimals() {
        assertThatThrownBy(() -> Paise.ofRupees(new BigDecimal("1.234")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void addsTwoAmounts() {
        assertThat(new Paise(100).plus(new Paise(250))).isEqualTo(new Paise(350));
    }

    @Test
    void convertsBackToRupees() {
        assertThat(new Paise(49950).toRupees()).isEqualByComparingTo("499.50");
    }
}
