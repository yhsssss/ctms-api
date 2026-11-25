package com.ctms.domain.user.service;

import com.ctms.domain.user.entity.Role;
import com.ctms.domain.user.entity.RoleMapping;
import com.ctms.domain.user.entity.User;
import com.ctms.domain.user.repository.RoleMappingRepository;
import com.ctms.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * role_mapping 표를 읽어 자동 역할을 정한다. 캐시하지 않는다 — 표를 SQL 로 고치면 다음 로그인부터 바로 적용
 * (재시작 없음). 로그인 한 번에 작은 SELECT 하나.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RoleMappingService {

    private final RoleMappingRepository roleMappingRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public PortalRoleMapping current() {
        return PortalRoleMapping.of(roleMappingRepository.findAll());
    }

    @Transactional(readOnly = true)
    public List<RoleMapping> rows() {
        return roleMappingRepository.findAll();
    }

    /**
     * 표를 고친 뒤 로그인을 기다리지 않고 portal 사용자 전원의 자동 역할을 다시 맞춘다.
     * portal 에 붙지 않고, CTMS 에 저장된 portal 역할·직함(마지막 로그인 때 값)으로 계산한다.
     * 관리자가 지정한 역할은 그대로 — 실제 역할이 바뀌는 사람은 지정이 없는 사람뿐
     */
    @Transactional
    public RecalculateResult recalculate() {
        PortalRoleMapping mapping = current();
        int portalUsers = 0;
        int changed = 0;
        for (User user : userRepository.findAll()) {
            if (user.getPortalUserId() == null) continue;
            portalUsers++;
            Role before = user.getRole();
            user.updateAutoRole(mapping.map(user.getPortalRole(), user.getJobTitle()));
            if (before != user.getRole()) {
                changed++;
                log.info("CTMS role recalculated: {} {} -> {} (auto={}, override={})",
                        user.getEmail(), before, user.getRole(), user.getAutoRole(), user.getRoleOverride());
            }
        }
        return new RecalculateResult(portalUsers, changed);
    }

    public record RecalculateResult(int portalUsers, int changed) {}
}
