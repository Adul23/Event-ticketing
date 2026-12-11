package kz.kbtu.ticketing.booking.web.dto;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CreateBookingRequestTest {

    @Test
    void toStringMasksTheCardNumber() {
        var request = new CreateBookingRequest(7L, List.of(1L), "4242 4242 4242 1234");

        assertThat(request.toString())
                .contains("**** **** **** 1234")
                .doesNotContain("4242 4242")
                .doesNotContain("424242");
    }
}
