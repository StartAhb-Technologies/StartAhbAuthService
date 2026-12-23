package edutech.backend.repository;

import edutech.backend.entity.RoleName;
import edutech.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByUsername(String username);
    boolean existsByEmail(String email);
    boolean existsByMobileNo(String mobile_no);
    List<User> findByEmailContainingIgnoreCase(String email);
    List<User> findByFirstNameStartingWithIgnoreCase(String firstName);
    Optional<User> findByUsername(String username);
    Optional<User> findByEmail(String email);
    Optional<User> findByMobileNo(String mobile_no);
    boolean existsByClientCode(String clientCode);

    boolean existsByEmpCode(String empCode);
    @Query("SELECT DISTINCT u FROM User u JOIN u.roles r WHERE r.name IN :roleNames AND (u.accountStatus IS NULL OR UPPER(u.accountStatus) = 'ACTIVE')")
    List<User> findActiveUsersByRoles(@Param("roleNames") Collection<RoleName> roleNames);
    long countByManagerId(Long managerId);

    @Query("SELECT COUNT(DISTINCT u) FROM User u JOIN u.roles r WHERE r.name = :roleName")
    long countByRoleName(@Param("roleName") RoleName roleName);

    List<User> findTop10ByManagerIdIsNotNullOrderByCreatedAtDesc();
}