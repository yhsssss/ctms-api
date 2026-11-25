package com.ctms.domain.user.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** 실제 역할 = 관리자 지정이 있으면 그것, 없으면 portal 자동 역할 */
class UserRoleTest {

    private static User portalUser(Role autoRole) {
        User user = User.builder().email("a@test.com").password("x").name("A").build();
        user.linkPortal(1L, "A", "User", "CRA II", autoRole);
        return user;
    }

    @Test
    void autoRoleAppliesWithoutOverride() {
        User user = portalUser(Role.CRA);
        assertEquals(Role.CRA, user.getRole());
        assertNull(user.getRoleOverride());
    }

    @Test
    void overrideWinsAndSurvivesNextLogin() {
        User user = portalUser(Role.CRA);
        user.updateProfile("A", Role.PM);
        assertEquals(Role.PM, user.getRole());

        user.linkPortal(1L, "A", "User", "CRA II", Role.CRA);   // 다음 로그인
        assertEquals(Role.PM, user.getRole());
        assertEquals(Role.CRA, user.getAutoRole());
    }

    @Test
    void clearingOverrideFallsBackToAutoRole() {
        User user = portalUser(Role.CRA);
        user.updateProfile("A", Role.PM);
        user.updateProfile("A", null);
        assertEquals(Role.CRA, user.getRole());
        assertNull(user.getRoleOverride());
    }

    @Test
    void nameOnlySaveDoesNotPinAutoRole() {
        User user = portalUser(Role.CRA);
        user.updateProfile("Renamed", Role.CRA);   // 화면이 지금 역할을 그대로 보냄
        assertNull(user.getRoleOverride());

        user.linkPortal(1L, "Renamed", "User", "Data Manager", Role.DM);  // portal 직함이 바뀜
        assertEquals(Role.DM, user.getRole());
    }

    @Test
    void autoRoleChangeAppliesOnLogin() {
        User user = portalUser(Role.VIEWER);
        user.linkPortal(1L, "A", "User", "Project Manager", Role.PM);
        assertEquals(Role.PM, user.getRole());
    }

    @Test
    void localAccountKeepsGivenRole() {
        User user = User.builder().email("l@test.com").password("x").name("L")
                .role(Role.ADMIN).roleOverride(Role.ADMIN).build();
        user.updateProfile("L2", Role.ADMIN);
        assertEquals(Role.ADMIN, user.getRole());
        user.updateProfile("L2", null);
        assertNull(user.getRole());
    }
}
