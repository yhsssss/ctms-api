package com.ctms.domain.user.entity;

import com.ctms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "user")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor
public class User extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String password;

    @Column(nullable = false, length = 100)
    private String name;

    /**
     * 실제 권한에 쓰는 CTMS 역할 = 관리자 지정(roleOverride)이 있으면 그것, 없으면 자동(autoRole).
     * 둘 중 하나가 바뀔 때 함께 맞춘다 — 권한 확인·배정 목록은 이 칸만 본다
     */
    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private Role role;

    /** portal 역할·직함으로 정해지는 역할 ({@code PortalRoleMapping}). 로그인 때마다 다시 계산. 로컬 계정은 null */
    @Enumerated(EnumType.STRING)
    @Column(name = "auto_role", length = 10)
    private Role autoRole;

    /** CTMS 관리자가 지정한 역할. 있으면 자동 역할보다 우선, 지우면(null) 자동 역할로 돌아간다 */
    @Enumerated(EnumType.STRING)
    @Column(name = "role_override", length = 10)
    private Role roleOverride;

    /** portal 사용자 ID. 자체 생성 계정은 null */
    @Column(name = "portal_user_id", unique = true)
    private Long portalUserId;

    /** portal 역할 — Administrator / System Administrator / User  */
    @Column(name = "portal_role", length = 50)
    private String portalRole;

    @Column(name = "job_title", length = 100)
    private String jobTitle;

    @Column(name = "sig_image_path", length = 500)
    private String sigImagePath;

    @Builder.Default
    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    /**
     * 토큰 세대. JWT 의 ver 와 같아야 통한다 — 올리면 그때까지 발급된 토큰이 모두 무효가 된다
     * (로그아웃·비밀번호 변경·비활성화)
     */
    @Builder.Default
    @Column(name = "token_version", nullable = false)
    private int tokenVersion = 0;

    /**
     * 관리자의 역할 변경 — 바로 실제 역할이 된다 (권한은 요청마다 DB 에서 읽으므로 재로그인 불필요).
     * 자동 역할과 같은 값이면 지정으로 남기지 않는다(null) — 그래야 나중에 portal 직함·매핑이 바뀔 때 따라간다.
     * null 을 받으면 지정을 지워 자동 역할로 돌린다. 이름은 portal 에서 오므로 여기서 바꾸지 않는다 (2026-11-25)
     */
    public void changeRole(Role role) {
        this.roleOverride = (role == this.autoRole) ? null : role;
        applyEffectiveRole();
    }

    /** portal 로그인 성공 시마다 호출 — 로컬 계정이면 이때 portal 계정에 연결된다 */
    public void linkPortal(Long portalUserId, String name, String portalRole, String jobTitle, Role autoRole) {
        this.portalUserId = portalUserId;
        this.name = name;
        this.portalRole = portalRole;
        this.jobTitle = jobTitle;
        updateAutoRole(autoRole);
    }

    /** 자동 역할만 다시 맞춘다 — 로그인 때, 또는 매핑표를 고친 뒤 일괄 재계산 때. 관리자 지정이 있으면 실제 역할은 그대로 */
    public void updateAutoRole(Role autoRole) {
        this.autoRole = autoRole;
        applyEffectiveRole();
    }

    private void applyEffectiveRole() {
        this.role = roleOverride != null ? roleOverride : autoRole;
    }

    public void updatePassword(String encodedPassword) {
        this.password = encodedPassword;
    }

    public void updateSigImagePath(String path) {
        this.sigImagePath = path;
    }

    /** 이 계정으로 발급된 토큰을 모두 무효로 한다 */
    public void revokeTokens() { this.tokenVersion++; }

    /** 비활성화하면 쓰던 토큰도 끊는다 — 다시 활성화해도 예전 토큰은 살아나지 않는다 */
    public void deactivate() {
        this.isActive = false;
        revokeTokens();
    }
    public void activate()   { this.isActive = true; }
}
