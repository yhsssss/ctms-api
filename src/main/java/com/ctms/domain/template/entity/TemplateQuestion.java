package com.ctms.domain.template.entity;

import com.ctms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

/**
 * 템플릿 질문. 질문 자체는 문구와 순서만 갖고, 실제 입력 형태는
 * {@link TemplateQuestionField} 가 질문당 1..N개로 정의함.
 */
@Entity
@Table(name = "template_question")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor
public class TemplateQuestion extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "template_id", nullable = false)
    private ReportTemplate template;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "section_id")
    private TemplateSection section;

    @Column(name = "question_text", nullable = false, columnDefinition = "TEXT")
    private String label;

    /** 질문 아래 안내문 (범례 등) */
    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(name = "order_index", nullable = false)
    private int orderIndex;

    @Builder.Default
    @Column(name = "is_deleted", nullable = false)
    private boolean isDeleted = false;

    public void update(TemplateSection section, String label, String note, int orderIndex) {
        this.section = section;
        this.label = label;
        this.note = note;
        this.orderIndex = orderIndex;
    }

    public void softDelete() { this.isDeleted = true; }
}
