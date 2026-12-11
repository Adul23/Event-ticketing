package kz.kbtu.ticketing.identity.persistence;

import kz.kbtu.ticketing.identity.domain.AppUser;
import kz.kbtu.ticketing.identity.domain.Role;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * What the application layer uses to load and save users. Takes and returns domain objects only.
 * Transactions are started by the application layer, not here.
 */
@Component
public class AppUserPersistenceAdapter {

    private final AppUserJpaRepository repository;
    private final AppUserPersistenceMapper mapper;

    public AppUserPersistenceAdapter(AppUserJpaRepository repository, AppUserPersistenceMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    public Optional<AppUser> findById(String id) {
        return repository.findWithRolesById(id).map(mapper::toDomain);
    }

    public Optional<AppUser> findByEmail(String email) {
        return repository.findWithRolesByEmail(email).map(mapper::toDomain);
    }

    public boolean existsByEmail(String email) {
        return repository.existsByEmail(email);
    }

    /** Insert a new user, or update the roles/enabled flag of an existing one. */
    public AppUser save(AppUser user) {
        AppUserEntity entity = repository.findWithRolesById(user.getId()).orElse(null);
        if (entity == null) {
            entity = mapper.toNewEntity(user);
        } else {
            entity.setEnabled(user.isEnabled());
            entity.replaceRoles(mapper.toRoleEntities(user.getRoles()));
        }
        return mapper.toDomain(repository.save(entity));
    }

    /** Paged + filtered search in exactly 3 SQL statements (ids, count, users with roles). */
    public Page<AppUser> search(Role role, Boolean enabled, String emailPart, Pageable pageable) {
        Page<String> ids = repository.searchIds(role, enabled, emailPart, pageable);
        if (ids.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, ids.getTotalElements());
        }
        Map<String, AppUserEntity> byId = repository.findAllByIdIn(ids.getContent()).stream()
                .collect(Collectors.toMap(AppUserEntity::getId, Function.identity()));
        // findAllByIdIn does not keep the page order, so we put them back in the order of the ids.
        return ids.map(id -> mapper.toDomain(byId.get(id)));
    }
}
