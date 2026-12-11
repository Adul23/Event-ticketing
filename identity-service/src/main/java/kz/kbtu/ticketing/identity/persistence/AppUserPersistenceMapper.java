package kz.kbtu.ticketing.identity.persistence;

import kz.kbtu.ticketing.identity.domain.AppUser;
import kz.kbtu.ticketing.identity.domain.Role;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.stream.Collectors;

/** Entity <-> domain. Entities stay in this package; the rest of the service only sees AppUser. */
@Component
class AppUserPersistenceMapper {

    AppUserEntity toNewEntity(AppUser user) {
        var entity = new AppUserEntity(user.getId(), user.getEmail(), user.getPasswordHash(),
                user.isEnabled(), user.getCreatedAt());
        for (UserRoleEntity role : toRoleEntities(user.getRoles())) {
            entity.addRole(role);
        }
        return entity;
    }

    Set<UserRoleEntity> toRoleEntities(Set<Role> roles) {
        return roles.stream().map(UserRoleEntity::new).collect(Collectors.toSet());
    }

    AppUser toDomain(AppUserEntity entity) {
        Set<Role> roles = entity.getRoles().stream().map(UserRoleEntity::getRole).collect(Collectors.toSet());
        return AppUser.restore(entity.getId(), entity.getEmail(), entity.getPasswordHash(),
                roles, entity.isEnabled(), entity.getCreatedAt());
    }
}
