package kz.kbtu.ticketing.identity.web;

import kz.kbtu.ticketing.identity.domain.AppUser;
import kz.kbtu.ticketing.identity.web.dto.UserResponse;
import org.springframework.stereotype.Component;

/** Domain -> response DTO. Controllers never return domain objects or entities. */
@Component
public class IdentityWebMapper {

    public UserResponse toResponse(AppUser user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getRoles(), user.isEnabled(), user.getCreatedAt());
    }
}
