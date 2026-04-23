package com.ctms.domain.site.entity;

import com.ctms.common.BaseEntity;
import com.ctms.domain.study.entity.Study;
import com.ctms.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "site",
        uniqueConstraints = @UniqueConstraint(name = "uk_site_study_cd", columnNames = {"study_id", "site_cd"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor
public class Site extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "study_id", nullable = false)
    private Study study;

    @Column(name = "site_cd", nullable = false, length = 100)
    private String siteCd;

    @Column(name = "site_name", nullable = false, length = 300)
    private String siteName;

    @Column(name = "site_address", length = 500)
    private String siteAddress;

    @Column(name = "pi_name", length = 100)
    private String piName;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_cra")
    private User assignedCra;

    @Builder.Default
    @Column(nullable = false, length = 20)
    private String status = "active";

    public void update(String siteName, String siteAddress, String piName, User assignedCra) {
        this.siteName = siteName;
        this.siteAddress = siteAddress;
        this.piName = piName;
        this.assignedCra = assignedCra;
    }
}
