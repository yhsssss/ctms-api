package com.ctms.domain.study.entity;

import com.ctms.common.BaseEntity;
import com.ctms.domain.site.entity.Site;
import com.ctms.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "study_site",
        uniqueConstraints = @UniqueConstraint(name = "uk_study_site", columnNames = {"study_id", "site_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StudySite extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "study_id", nullable = false)
    private Study study;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "site_id", nullable = false)
    private Site site;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_cra_id")
    private User assignedCra;

    public static StudySite of(Study study, Site site, User assignedCra) {
        StudySite ss = new StudySite();
        ss.study       = study;
        ss.site        = site;
        ss.assignedCra = assignedCra;
        return ss;
    }

    public void assignCra(User cra) {
        this.assignedCra = cra;
    }
}
