package com.ctms.domain.questionbank.entity;

import com.ctms.common.BaseEntity;
import com.ctms.domain.template.entity.AnswerType;
import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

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
    private String reportType;   // PSV/SIV/IMV/COV/IPMV or null(공통)

    @Column(name = "section_hint", length = 200)
    private String sectionHint;  // 섹션 이름 힌트

    @Column(name = "label", nullable = false, columnDefinition = "TEXT")
    private String label;

    @Builder.Default
    @Column(name = "order_index", nullable = false)
    private int orderIndex = 0;

    /** 템플릿 질문과 마찬가지로 입력칸의 묶음. 최소 1개 */
    @Builder.Default
    @OneToMany(mappedBy = "bank", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orderIndex ASC")
    private List<QuestionBankField> fields = new ArrayList<>();

    public void update(String reportType, String sectionHint, String label, int orderIndex) {
        this.reportType = reportType;
        this.sectionHint = sectionHint;
        this.label = label;
        this.orderIndex = orderIndex;
    }

    /** 입력칸 목록을 비움 — 수정은 통째 교체라 비운 뒤 addField 로 다시 채움. 참조하는 답변이 없어 소프트 삭제가 필요 없음 */
    public void clearFields() {
        fields.clear();
    }

    /** 순서는 추가한 순서 */
    public void addField(String fieldLabel, AnswerType answerType, String response, boolean isRequired) {
        fields.add(QuestionBankField.of(this, fieldLabel, answerType, response, fields.size(), isRequired));
    }
}
