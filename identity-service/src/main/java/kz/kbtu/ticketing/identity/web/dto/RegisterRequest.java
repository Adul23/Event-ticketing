package kz.kbtu.ticketing.identity.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = 8, max = 72) String password) {

    /** Never print the password: logs and exception messages only ever see the email. */
    @Override
    public String toString() {
        return "RegisterRequest[email=" + email + ", password=****]";
    }
}
