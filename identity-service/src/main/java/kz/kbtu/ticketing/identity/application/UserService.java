package kz.kbtu.ticketing.identity.application;

import kz.kbtu.ticketing.identity.domain.AppUser;
import kz.kbtu.ticketing.identity.domain.Role;
import kz.kbtu.ticketing.identity.persistence.AppUserPersistenceAdapter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

/** Use cases behind /api/v1/users: self profile, admin search, role changes, block/unblock. */
@Service
@Transactional
public class UserService {

    private final AppUserPersistenceAdapter users;

    public UserService(AppUserPersistenceAdapter users) {
        this.users = users;
    }

    @Transactional(readOnly = true)
    public AppUser get(String id) {
        return users.findById(id).orElseThrow(() -> new UserNotFoundException(id));
    }

    @Transactional(readOnly = true)
    public Page<AppUser> search(Role role, Boolean enabled, String emailPart, Pageable pageable) {
        return users.search(role, enabled, emailPart, pageable);
    }

    /** ADMIN replaces the full role set; AppUser itself refuses an empty one (422). */
    public AppUser changeRoles(String id, Set<Role> roles) {
        AppUser user = get(id);
        user.changeRoles(roles);
        return users.save(user);
    }

    public AppUser setEnabled(String id, boolean enabled) {
        AppUser user = get(id);
        if (enabled) {
            user.enable();
        } else {
            user.disable();
        }
        return users.save(user);
    }
}
