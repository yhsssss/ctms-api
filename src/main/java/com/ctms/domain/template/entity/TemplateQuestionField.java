package com.ctms.domain.template.entity;

import com.ctms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.util.Arrays;
import java.util.List;

/**
 * 질문 하나에 속한 입력칸. 질문은 입력칸의 묶음이고, 실제 답변은 입력칸 단위로 저장됨.
 * (예: "IRB 승인 확인" 질문 = SINGLE_SELECT(Y,N,N/A) 입력칸 + TEXTAREA 코멘트 입력칸)
 */
@Entity
@Table(name = "template_question_field")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor
public class TemplateQuestionField extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id", nullable = false)
    private TemplateQuestion question;

    /** 입력칸이 하나뿐이면 null (질문 라벨이 곧 입력칸 라벨) */
    @Column(name = "field_label", length = 300)
    private String fieldLabel;

    @Enumerated(EnumType.STRING)
    @Column(name = "answer_type", nullable = false, length = 20)
    private AnswerType answerType;

    /** 콤마 구분 선택지 목록. SELECT 계열이 아니면 null */
    @Column(name = "response", length = 500)
    private String response;

    /** TABLE 입력칸의 열 정의 JSON ({@link TableColumn} 목록). TABLE 이 아니면 null */
    @Column(name = "table_columns", columnDefinition = "TEXT")
    private String tableColumns;

    @Column(name = "order_index", nullable = false)
    private int orderIndex;

    @Builder.Default
    @Column(name = "is_required", nullable = false)
    private boolean isRequired = false;

    @Builder.Default
    @Column(name = "is_deleted", nullable = false)
    private boolean isDeleted = false;

    public void update(String fieldLabel, AnswerType answerType, String response, String tableColumns,
                       int orderIndex, boolean isRequired) {
        this.fieldLabel = fieldLabel;
        this.answerType = answerType;
        this.response = normalizeResponse(answerType, response);
        this.tableColumns = answerType == AnswerType.TABLE ? tableColumns : null;
        this.orderIndex = orderIndex;
        this.isRequired = isRequired;
    }

    public void softDelete() { this.isDeleted = true; }

    /** TABLE 입력칸의 열. TABLE 이 아니면 빈 목록 */
    public List<TableColumn> columns() {
        return answerType == AnswerType.TABLE ? TableColumn.parse(tableColumns) : List.of();
    }

    /** 선택지 목록. SELECT 계열이 아니거나 비어 있으면 빈 리스트 */
    public List<String> choices() {
        if (response == null || response.isBlank()) return List.of();
        return Arrays.stream(response.split(",")).map(String::trim).filter(c -> !c.isEmpty()).toList();
    }

    /** SELECT 계열이 아닌 입력칸에 선택지가 딸려오면 버림 — 두 군데에 진실이 생기는 것을 막음 */
    public static String normalizeResponse(AnswerType answerType, String response) {
        return (answerType != null && answerType.isSelect()) ? response : null;
    }
}
