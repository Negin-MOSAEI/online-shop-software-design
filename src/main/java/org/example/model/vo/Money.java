package org.example.model.vo;

import org.example.model.exception.ValidationException;
import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Money implements Comparable<Money> {

    private static final int SCALE = 2;
    private final BigDecimal amount;

    public Money(BigDecimal amount) {
        if (amount == null) {
            throw new ValidationException("Amount cannot be null.");
        }
        if (amount.signum() < 0) {
            throw new ValidationException("Amount cannot be negative.");
        }
        this.amount = amount.setScale(SCALE, RoundingMode.HALF_UP);
    }

    public static Money of(String amount) {
        if (amount == null || amount.isBlank()) {
            throw new ValidationException("Amount cannot be empty.");
        }
        try {
            return new Money(new BigDecimal(amount));
        } catch (NumberFormatException e) {
            throw new ValidationException("Amount must be numeric.");
        }
    }

    public static Money zero() {
        return new Money(BigDecimal.ZERO);
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public Money add(Money other) {
        if (other == null) {
            throw new ValidationException("Other money cannot be null.");
        }
        return new Money(amount.add(other.amount));
    }

    public Money multiply(int quantity) {
        if (quantity < 0) {
            throw new ValidationException("Quantity cannot be negative.");
        }
        return new Money(amount.multiply(BigDecimal.valueOf(quantity)));
    }

    @Override
    public int compareTo(Money other) {
        if (other == null) {
            throw new ValidationException("Other money cannot be null.");
        }
        return amount.compareTo(other.amount);
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof Money)) {
            return false;
        }
        Money money = (Money) object;
        return amount.compareTo(money.amount) == 0;
    }

    @Override
    public int hashCode() {
        return amount.stripTrailingZeros().hashCode();
    }

    @Override
    public String toString() {
        return amount.toPlainString();
    }
}
