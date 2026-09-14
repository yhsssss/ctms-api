package com.ctms.infrastructure.security;

import com.ctms.domain.user.entity.Role;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

@Getter
public class UserPrincipal implements UserDetails {

    /** portal 에서 관리자로 취급하는 역할 값 */
    private static final Set<String> PORTAL_ADMIN_ROLES =
            Set.of("Administrator", "System Administrator");

    private final Long id;
    private final String email;
    private final String password;
    /** CTMS 업무 역할. 관리자가 지정하기 전에는 null */
    private final Role role;
    /** portal 역할. 자체 생성 계정은 null */
    private final String portalRole;
    private final boolean active;

    public UserPrincipal(Long id, String email, String password, Role role,
                         String portalRole, boolean active) {
        this.id = id;
        this.email = email;
        this.password = password;
        this.role = role;
        this.portalRole = portalRole;
        this.active = active;
    }

    /**
     * 권한은 두 곳에서 나온다.
     * - portal 의 Administrator / System Administrator → ROLE_ADMIN (관리자 권한은 portal 이 정한다)
     * - CTMS 업무 역할 → ROLE_PM / ROLE_CRA / ROLE_DM (자체 생성 계정의 ROLE_ADMIN 포함)
     * 역할이 지정되지 않은 사용자는 권한이 없어 로그인만 가능
     */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        Set<GrantedAuthority> authorities = new LinkedHashSet<>();
        if (portalRole != null && PORTAL_ADMIN_ROLES.contains(portalRole)) {
            authorities.add(new SimpleGrantedAuthority("ROLE_" + Role.ADMIN.name()));
        }
        if (role != null) {
            authorities.add(new SimpleGrantedAuthority("ROLE_" + role.name()));
        }
        return authorities;
    }

    @Override public String getUsername() { return email; }
    @Override public boolean isAccountNonExpired() { return true; }
    @Override public boolean isAccountNonLocked() { return true; }
    @Override public boolean isCredentialsNonExpired() { return true; }
    @Override public boolean isEnabled() { return active; }
}
