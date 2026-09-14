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

    public void updateProfile(String name, Role role) {
        this.name = name;
        this.role = role;   // null = 역할 미지정
    }

    public void syncFromPortal(String name, String portalRole, String jobTitle) {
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

    public void deactivate() { this.isActive = false; }
    public void activate()   { this.isActive = true; }
}
