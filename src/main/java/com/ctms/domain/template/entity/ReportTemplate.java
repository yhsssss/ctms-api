package com.ctms.domain.template.entity;

import com.ctms.common.BaseEntity;
import com.ctms.domain.study.entity.Study;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "report_template",
        uniqueConstraints = @UniqueConstraint(name = "uk_template_study_type",
                columnNames = {"study_id", "report_type"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor
public class ReportTemplate extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "study_id", nullable = false)
    private Study study;

    @Column(name = "report_type", nullable = false, length = 100)
    private String reportType;
}
