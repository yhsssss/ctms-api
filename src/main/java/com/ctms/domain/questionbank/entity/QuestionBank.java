package com.ctms.domain.questionbank.entity;

import com.ctms.common.BaseEntity;
import com.ctms.domain.template.entity.AnswerType;
import com.ctms.domain.template.entity.TemplateQuestionField;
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

    /** 뱅크 항목은 입력칸 1개로 고정 — 템플릿으로 가져온 뒤 질문 편집에서 입력칸을 늘림 */
    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "answer_type", nullable = false, length = 20)
    private AnswerType answerType = AnswerType.TEXT;

    @Column(name = "response", length = 500)
    private String response;     // 선택지 목록 (SELECT 계열만)

    @Builder.Default
    @Column(name = "is_required", nullable = false)
    private boolean isRequired = false;

    @Builder.Default
    @Column(name = "order_index", nullable = false)
    private int orderIndex = 0;

    public void update(String reportType, String sectionHint, String label,
                       AnswerType answerType, String response, boolean isRequired, int orderIndex) {
        this.reportType = reportType;
        this.sectionHint = sectionHint;
        this.label = label;
        this.answerType = answerType;
        this.response = TemplateQuestionField.normalizeResponse(answerType, response);
        this.isRequired = isRequired;
        this.orderIndex = orderIndex;
    }
}
