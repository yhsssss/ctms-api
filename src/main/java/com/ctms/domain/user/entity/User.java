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

    /** CTMS 업무 역할. portal 에서 넘어온 직후에는 비어 있고 관리자가 지정 */
    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private Role role;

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

    public void updateProfile(String name, Role role) {
        this.name = name;
        this.role = role;   // null = 역할 미지정
    }

    /** portal 로그인 성공 시마다 호출 — 로컬 계정이면 이때 portal 계정에 연결된다 */
    public void linkPortal(Long portalUserId, String name, String portalRole, String jobTitle) {
        this.portalUserId = portalUserId;
        this.name = name;
        this.portalRole = portalRole;
        this.jobTitle = jobTitle;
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
