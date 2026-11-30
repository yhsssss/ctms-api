package com.ctms.domain.report.entity;

import com.ctms.common.BaseCreateOnlyEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "report_attendee")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReportAttendee extends BaseCreateOnlyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "report_id", nullable = false)
    private Report report;

    @Column(length = 300)
    private String organization;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 100)
    private String title;

    /** On-site 방문에 원격으로 들어온 참석자. 방문 전체의 On-site/Remote(visitType)와는 별개 */
    @Column(name = "is_remote", nullable = false)
    private boolean remote;

    public static ReportAttendee of(Report report, String organization, String name, String title, boolean remote) {
        ReportAttendee a = new ReportAttendee();
        a.report = report;
        a.organization = organization;
        a.name = name;
        a.title = title;
        a.remote = remote;
        return a;
    }
}
