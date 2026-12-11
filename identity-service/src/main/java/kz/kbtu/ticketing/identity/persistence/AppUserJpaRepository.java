package kz.kbtu.ticketing.identity.persistence;

import kz.kbtu.ticketing.identity.domain.Role;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface AppUserJpaRepository extends JpaRepository<AppUserEntity, String> {

    /** One user with their roles in one SELECT (LEFT JOIN), not 1 + N. */
    @EntityGraph(attributePaths = "roles")
    Optional<AppUserEntity> findWithRolesById(String id);

    @EntityGraph(attributePaths = "roles")
    Optional<AppUserEntity> findWithRolesByEmail(String email);

    boolean existsByEmail(String email);

    /**
     * Search, query 1 of 2: only the ids of one page. Every filter is optional (null = no filter).
     * The role filter uses EXISTS against user_role, so a user with several roles is never
     * duplicated in the result. We do not fetch roles here: LIMIT/OFFSET together with a
     * collection fetch join would make Hibernate load ALL rows and page in memory.
     * emailPart is cast to String: a null parameter has no type of its own, and PostgreSQL then
     * reads it as bytea, so lower(...) fails with "function lower(bytea) does not exist".
     */
    @Query(value = """
            select u.id from AppUserEntity u
            where (:enabled is null or u.enabled = :enabled)
              and (cast(:emailPart as String) is null
                   or lower(u.email) like lower(concat('%', cast(:emailPart as String), '%')))
              and (:role is null or exists (select 1 from UserRoleEntity r where r.user = u and r.role = :role))
            """,
            countQuery = """
            select count(u) from AppUserEntity u
            where (:enabled is null or u.enabled = :enabled)
              and (cast(:emailPart as String) is null
                   or lower(u.email) like lower(concat('%', cast(:emailPart as String), '%')))
              and (:role is null or exists (select 1 from UserRoleEntity r where r.user = u and r.role = :role))
            """)
    Page<String> searchIds(@Param("role") Role role,
                           @Param("enabled") Boolean enabled,
                           @Param("emailPart") String emailPart,
                           Pageable pageable);

    /** Search, query 2 of 2: those users with their roles in one SELECT (entity graph). */
    @EntityGraph(attributePaths = "roles")
    List<AppUserEntity> findAllByIdIn(Collection<String> ids);
}
