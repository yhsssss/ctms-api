package com.ctms.domain.questionbank.entity;

import com.ctms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "question_bank")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor
public class QuestionBank extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "report_type", length = 10)
    private String reportType;   // PSV/SIV/IMV/COV or null(공통)

    @Column(name = "section_hint", length = 200)
    private String sectionHint;  // 섹션 이름 힌트

    @Column(name = "label", nullable = false, columnDefinition = "TEXT")
    private String label;

    @Column(name = "response", length = 500)
    private String response;     // "Y,N,N/A" or null

    @Builder.Default
    @Column(name = "is_required", nullable = false)
    private boolean isRequired = false;

    @Builder.Default
    @Column(name = "order_index", nullable = false)
    private int orderIndex = 0;

    public void update(String reportType, String sectionHint, String label,
                       String response, boolean isRequired, int orderIndex) {
        this.reportType = reportType;
        this.sectionHint = sectionHint;
        this.label = label;
        this.response = response;
        this.isRequired = isRequired;
        this.orderIndex = orderIndex;
    }
}
