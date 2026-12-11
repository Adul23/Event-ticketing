package kz.kbtu.ticketing.identity.domain;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AppUserTest {

    private static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");

    private static AppUser customer() {
        return AppUser.register("user-1", "buyer@demo.test", "{bcrypt}hash", NOW);
    }

    @Test
    void registeredUserIsCustomerOnlyAndEnabled() {
        AppUser user = customer();

        assertThat(user.getRoles()).containsExactly(Role.CUSTOMER);
        assertThat(user.isEnabled()).isTrue();
        assertThat(user.hasRole(Role.ORGANIZER)).isFalse();
    }

    @Test
    void changeRolesReplacesTheWholeSet() {
        AppUser user = customer();

        user.changeRoles(EnumSet.of(Role.CUSTOMER, Role.ORGANIZER));

        assertThat(user.getRoles()).containsExactlyInAnyOrder(Role.CUSTOMER, Role.ORGANIZER);
    }

    @Nested
    class AtLeastOneRole {

        @Test
        void changeRolesToAnEmptySetIsRejected() {
            AppUser user = customer();

            assertThatThrownBy(() -> user.changeRoles(Set.of()))
                    .isInstanceOf(RoleAssignmentException.class)
                    .hasMessageContaining("at least one role");

            assertThat(user.getRoles()).containsExactly(Role.CUSTOMER); // unchanged
        }

        @Test
        void restoringFromTheDatabaseWithNoRolesIsAlsoRejected() {
            assertThatThrownBy(() -> AppUser.restore("user-1", "buyer@demo.test", "{bcrypt}hash",
                    Set.of(), true, NOW))
                    .isInstanceOf(RoleAssignmentException.class);
        }
    }

    @Test
    void disableThenEnable() {
        AppUser user = customer();

        user.disable();
        assertThat(user.isEnabled()).isFalse();

        user.enable();
        assertThat(user.isEnabled()).isTrue();
    }

    @Test
    void isOwnedByComparesTheId() {
        AppUser user = customer();

        assertThat(user.isOwnedBy("user-1")).isTrue();
        assertThat(user.isOwnedBy("someone-else")).isFalse();
    }
}
