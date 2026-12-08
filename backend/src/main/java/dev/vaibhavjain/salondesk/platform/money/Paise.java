package dev.vaibhavjain.salondesk.platform.money;

import java.math.BigDecimal;
import java.util.Objects;

/** An amount of money in paise (1 rupee = 100 paise). Never negative. */
public record Paise(long value) {

    private static final int RUPEE_DECIMALS = 2;

    public Paise {
        if (value < 0) {
            throw new IllegalArgumentException("Amount cannot be negative");
        }
    }

    /** Converts rupees such as 499.50 to paise. More than two decimals is an error, never rounded. */
    public static Paise ofRupees(BigDecimal rupees) {
        Objects.requireNonNull(rupees, "rupees");
        if (rupees.stripTrailingZeros().scale() > RUPEE_DECIMALS) {
            throw new IllegalArgumentException("Rupees can have at most two decimals");
        }
        return new Paise(rupees.movePointRight(RUPEE_DECIMALS).longValueExact());
    }

    public Paise plus(Paise other) {
        return new Paise(Math.addExact(value, other.value));
    }

    public BigDecimal toRupees() {
        return BigDecimal.valueOf(value, RUPEE_DECIMALS);
    }
}
