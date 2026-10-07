package com.ctms.domain.questionbank.entity;

import com.ctms.common.BaseCreateOnlyEntity;
import com.ctms.domain.template.entity.AnswerType;
import com.ctms.domain.template.entity.TemplateQuestionField;
import jakarta.persistence.*;
import lombok.*;

/**
 * 뱅크 항목 하나에 속한 입력칸 — template_question_field 와 같은 모양.
 * 뱅크 항목은 답변이 참조하지 않으므로 수정은 통째 교체이고, 행 자체는 고쳐 쓰지 않음.
 */
@Entity
@Table(name = "question_bank_field")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor
public class QuestionBankField extends BaseCreateOnlyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bank_id", nullable = false)
    private QuestionBank bank;

    /** 입력칸이 하나뿐이면 null (질문 라벨이 곧 입력칸 라벨) */
    @Column(name = "field_label", length = 300)
    private String fieldLabel;

    @Enumerated(EnumType.STRING)
    @Column(name = "answer_type", nullable = false, length = 20)
    private AnswerType answerType;

    /** 콤마 구분 선택지 목록. SELECT 계열이 아니면 null */
    @Column(name = "response", length = 500)
    private String response;

    @Column(name = "order_index", nullable = false)
    private int orderIndex;

    @Builder.Default
    @Column(name = "is_required", nullable = false)
    private boolean isRequired = false;

    static QuestionBankField of(QuestionBank bank, String fieldLabel, AnswerType answerType,
                                String response, int orderIndex, boolean isRequired) {
        return QuestionBankField.builder()
                .bank(bank)
                .fieldLabel(fieldLabel)
                .answerType(answerType)
                .response(TemplateQuestionField.normalizeResponse(answerType, response))
                .orderIndex(orderIndex)
                .isRequired(isRequired)
                .build();
    }
}
