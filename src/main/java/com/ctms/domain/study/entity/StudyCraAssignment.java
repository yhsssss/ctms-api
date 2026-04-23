package com.ctms.domain.study.entity;

import com.ctms.common.BaseCreateOnlyEntity;
import com.ctms.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "study_cra_assignment",
        uniqueConstraints = @UniqueConstraint(name = "uk_sca_study_cra", columnNames = {"study_id", "cra_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StudyCraAssignment extends BaseCreateOnlyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "study_id", nullable = false)
    private Study study;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cra_id", nullable = false)
    private User cra;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_by", nullable = false)
    private User assignedBy;

    public static StudyCraAssignment of(Study study, User cra, User assignedBy) {
        StudyCraAssignment a = new StudyCraAssignment();
        a.study = study;
        a.cra = cra;
        a.assignedBy = assignedBy;
        return a;
    }
}
