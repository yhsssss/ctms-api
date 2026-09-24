package com.ctms.domain.report.entity;

import com.ctms.common.BaseCreateOnlyEntity;
import jakarta.persistence.*;
import lombok.*;

/**
 * 제출 시점의 리포트 전체를 떠둔 것.
 *
 * 제출될 때마다 한 행이 쌓이고 이후 수정되지 않는다. 현재 리포트와 비교하면
 * "제출본과 무엇이 달라졌나"가 그대로 나오므로, 저장 경로마다 변경 로그를 심지 않아도 된다.
 */
@Entity
@Table(name = "report_snapshot",
        uniqueConstraints = @UniqueConstraint(name = "uk_snapshot_report_seq",
                columnNames = {"report_id", "seq"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReportSnapshot extends BaseCreateOnlyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "report_id", nullable = false)
    private Report report;

    /** 제출 회차. 재제출하면 2, 3... 으로 쌓인다 */
    @Column(name = "seq", nullable = false)
    private int seq;

    /** 헤더 + 답변(fieldId→value) + 참석자를 담은 JSON */
    @Column(name = "payload", nullable = false, columnDefinition = "TEXT")
    private String payload;

    public static ReportSnapshot of(Report report, int seq, String payload) {
        ReportSnapshot s = new ReportSnapshot();
        s.report = report;
        s.seq = seq;
        s.payload = payload;
        return s;
    }
}
