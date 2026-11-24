package com.ctms.domain.user.repository;

import com.ctms.domain.user.entity.Role;
import com.ctms.domain.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    Optional<User> findByPortalUserId(Long portalUserId);
    boolean existsByEmail(String email);
    List<User> findByRole(Role role);
    List<User> findByRoleInAndIsActive(List<Role> roles, boolean isActive);
    List<User> findByRoleAndIsActive(Role role, boolean isActive);
}
