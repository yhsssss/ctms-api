package com.ctms.domain.user.repository;

import com.ctms.domain.user.entity.RoleMapping;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleMappingRepository extends JpaRepository<RoleMapping, Long> {
}
