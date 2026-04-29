package com.ctms.domain.study.entity;

import com.ctms.common.BaseCreateOnlyEntity;
import com.ctms.domain.site.entity.Site;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "study_site",
        uniqueConstraints = @UniqueConstraint(name = "uk_study_site", columnNames = {"study_id", "site_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StudySite extends BaseCreateOnlyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "study_id", nullable = false)
    private Study study;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "site_id", nullable = false)
    private Site site;

    public static StudySite of(Study study, Site site) {
        StudySite ss = new StudySite();
        ss.study = study;
        ss.site  = site;
        return ss;
    }
}
