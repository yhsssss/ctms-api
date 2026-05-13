package com.ctms.domain.template.entity;

import com.ctms.common.BaseEntity;
import com.ctms.domain.study.entity.Study;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "report_template",
        uniqueConstraints = @UniqueConstraint(name = "uk_template_study_type_ver",
                columnNames = {"study_id", "report_type", "version_no"}))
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

    @Builder.Default
    @Column(name = "version_no", nullable = false)
    private int versionNo = 1;

    @Column(name = "nickname", length = 200)
    private String nickname;

    @Builder.Default
    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "header_config", columnDefinition = "TEXT")
    private String headerConfig;

    public void updateNickname(String nickname) {
        this.nickname = nickname;
    }

    public void updateHeaderConfig(String headerConfig) {
        this.headerConfig = headerConfig;
    }

    public void activate()   { this.isActive = true; }
    public void deactivate() { this.isActive = false; }
}
