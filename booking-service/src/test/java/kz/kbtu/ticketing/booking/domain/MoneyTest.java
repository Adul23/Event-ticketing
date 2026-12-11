package kz.kbtu.ticketing.booking.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyTest {

    @Test
    void plusAddsExactlyAndKeepsTwoDecimals() {
        // given
        Money a = Money.of("0.10", "KZT");
        Money b = Money.of("0.2", "KZT");

        // when
        Money sum = a.plus(b);

        // then
        assertThat(sum).isEqualTo(Money.of("0.30", "KZT"));
        assertThat(sum.amount()).isEqualByComparingTo(new BigDecimal("0.30"));
    }

    @Test
    void cannotAddDifferentCurrencies() {
        assertThatThrownBy(() -> Money.of("1", "KZT").plus(Money.of("1", "USD")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void cannotBeNegative() {
        assertThatThrownBy(() -> Money.of("-1", "KZT"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void doesNotSilentlyRoundFractionsOfATiyn() {
        assertThatThrownBy(() -> Money.of("10.005", "KZT"))
                .isInstanceOf(ArithmeticException.class);
    }
}
