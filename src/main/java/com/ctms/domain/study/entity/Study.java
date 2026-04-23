package com.ctms.domain.study.entity;

import com.ctms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "study")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor
public class Study extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "protocol_no", nullable = false, unique = true, length = 100)
    private String protocolNo;

    @Column(nullable = false, length = 500)
    private String title;

    @Column(nullable = false, length = 200)
    private String sponsor;

    @Column(name = "project_cd", length = 100)
    private String projectCd;

    @Column(length = 200)
    private String drug;

    @Column(length = 500)
    private String indication;

    @Column(name = "study_population", length = 50)
    private String studyPopulation;

    @Builder.Default
    @Column(nullable = false, length = 20)
    private String status = "active";

    public void update(String protocolNo, String title, String sponsor, String projectCd,
                       String drug, String indication, String studyPopulation) {
        this.protocolNo = protocolNo;
        this.title = title;
        this.sponsor = sponsor;
        this.projectCd = projectCd;
        this.drug = drug;
        this.indication = indication;
        this.studyPopulation = studyPopulation;
    }

    public void close() { this.status = "closed"; }
}
