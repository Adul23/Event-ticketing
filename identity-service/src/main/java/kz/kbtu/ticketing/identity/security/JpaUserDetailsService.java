package kz.kbtu.ticketing.identity.security;

import kz.kbtu.ticketing.identity.persistence.AppUserPersistenceAdapter;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/** username == email. AppUser does not implement UserDetails, so we wrap it in AppUserDetails. */
@Service
public class JpaUserDetailsService implements UserDetailsService {

    private final AppUserPersistenceAdapter users;

    public JpaUserDetailsService(AppUserPersistenceAdapter users) {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        return users.findByEmail(email)
                .map(AppUserDetails::new)
                .orElseThrow(() -> new UsernameNotFoundException("No user with email " + email));
    }
}
