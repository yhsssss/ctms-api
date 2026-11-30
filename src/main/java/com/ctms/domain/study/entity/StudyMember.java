package com.ctms.domain.study.entity;

import com.ctms.common.BaseCreateOnlyEntity;
import com.ctms.domain.user.entity.Role;
import com.ctms.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "study_member",
        uniqueConstraints = @UniqueConstraint(name = "uk_study_member", columnNames = {"study_id", "user_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StudyMember extends BaseCreateOnlyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "study_id", nullable = false)
    private Study study;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    /**
     * PD(Project Director) — 스터디당 1명, PM 멤버 중에서. PM/PA 리뷰를 마친 리포트의 최종 리뷰·승인자.
     * 역할(Role)이 아니라 스터디 지정이라, 같은 사람이 다른 스터디에서는 일반 PM 일 수 있음
     */
    @Column(name = "is_pd", nullable = false)
    private boolean pd;

    public static StudyMember of(Study study, User user) {
        StudyMember m = new StudyMember();
        m.study = study;
        m.user  = user;
        m.role  = user.getRole();
        return m;
    }

    public void setPd(boolean pd) { this.pd = pd; }
}
