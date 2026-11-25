package com.ctms.domain.user.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** 실제 역할 = 관리자 지정이 있으면 그것, 없으면 portal 자동 역할. 자동과 같은 값은 지정으로 남기지 않는다 */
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
    void changedRoleAppliesAtOnceAndSurvivesNextLogin() {
        User user = portalUser(Role.CRA);
        user.changeRole(Role.PM);
        assertEquals(Role.PM, user.getRole());
        assertEquals(Role.PM, user.getRoleOverride());

        user.linkPortal(1L, "A", "User", "CRA II", Role.CRA);   // 다음 로그인
        assertEquals(Role.PM, user.getRole());
        assertEquals(Role.CRA, user.getAutoRole());
    }

    @Test
    void choosingTheAutoRoleClearsOverride() {
        User user = portalUser(Role.CRA);
        user.changeRole(Role.PM);
        user.changeRole(Role.CRA);                 // 자동 역할과 같은 값
        assertEquals(Role.CRA, user.getRole());
        assertNull(user.getRoleOverride());

        user.linkPortal(1L, "A", "User", "Data Manager", Role.DM);  // 이후 portal 직함이 바뀌면 따라감
        assertEquals(Role.DM, user.getRole());
    }

    @Test
    void sendingCurrentAutoRoleDoesNotPinIt() {
        User user = portalUser(Role.VIEWER);
        user.changeRole(Role.VIEWER);              // 화면이 지금 역할을 그대로 보냄
        assertNull(user.getRoleOverride());
    }

    @Test
    void nullClearsOverride() {
        User user = portalUser(Role.CRA);
        user.changeRole(Role.PM);
        user.changeRole(null);
        assertEquals(Role.CRA, user.getRole());
        assertNull(user.getRoleOverride());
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
        user.changeRole(Role.ADMIN);
        assertEquals(Role.ADMIN, user.getRole());
        assertEquals(Role.ADMIN, user.getRoleOverride());
        user.changeRole(null);
        assertNull(user.getRole());
    }
}
