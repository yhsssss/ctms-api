package com.ctms.domain.template.entity;

import com.ctms.common.BaseEntity;
import com.ctms.domain.study.entity.Study;
import jakarta.persistence.*;
import lombok.*;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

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

    /** 27Oct2025 — 로케일에 따라 '10월' 이 되지 않도록 ENGLISH 고정 */
    private static final DateTimeFormatter NAME_DATE = DateTimeFormatter.ofPattern("ddMMMyyyy", Locale.ENGLISH);

    /** "AMSDP1 IMV Template 27Oct2025" — 편집 화면과 리포트 PDF 좌측 하단이 같은 이름을 씀 */
    public String displayName(String projectCd) {
        String prefix = projectCd != null && !projectCd.isBlank() ? projectCd + " " : "";
        String date = getCreateDttm() != null ? " " + getCreateDttm().format(NAME_DATE) : "";
        // IPMV 는 약어 대신 양식 이름 그대로 — "NTAMDP2 IP Monitoring Visit Template 1Sep2026"
        String type = "IPMV".equals(reportType) ? "IP Monitoring Visit" : reportType;
        return prefix + type + " Template" + date;
    }

    public void activate()   { this.isActive = true; }
    public void deactivate() { this.isActive = false; }
}
