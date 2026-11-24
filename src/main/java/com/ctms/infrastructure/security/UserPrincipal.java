package com.ctms.infrastructure.security;

import com.ctms.domain.user.entity.Role;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

@Getter
public class UserPrincipal implements UserDetails {

    private final Long id;
    private final String email;
    private final String password;
    /** CTMS 업무 역할. 관리자가 지정하기 전에는 null */
    private final Role role;
    /** portal 역할. 자체 생성 계정은 null */
    private final String portalRole;
    private final boolean active;
    /** 토큰 세대 — JWT 의 ver 와 비교 */
    private final int tokenVersion;

    public UserPrincipal(Long id, String email, String password, Role role,
                         String portalRole, boolean active, int tokenVersion) {
        this.id = id;
        this.email = email;
        this.password = password;
        this.role = role;
        this.portalRole = portalRole;
        this.active = active;
        this.tokenVersion = tokenVersion;
    }

    /**
     * 권한은 CTMS 업무 역할(ROLE_ADMIN / PM / CRA / DM)에서만 나온다.
     * portal 역할(portalRole)은 표시용일 뿐 CTMS 권한과 무관하다 — portal 관리자라도 CTMS 역할은 따로 지정.
     * 역할이 지정되지 않은 사용자는 권한이 없어 로그인만 가능
     */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return role == null ? List.of() : List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override public String getUsername() { return email; }
    @Override public boolean isAccountNonExpired() { return true; }
    @Override public boolean isAccountNonLocked() { return true; }
    @Override public boolean isCredentialsNonExpired() { return true; }
    @Override public boolean isEnabled() { return active; }
}
