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

    public static StudyMember of(Study study, User user) {
        StudyMember m = new StudyMember();
        m.study = study;
        m.user  = user;
        m.role  = user.getRole();
        return m;
    }
}
