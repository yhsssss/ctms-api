package com.ctms.domain.template.entity;

import com.ctms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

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

    @Enumerated(EnumType.STRING)
    @Column(name = "question_type", nullable = false, length = 20)
    private QuestionType questionType;

    @Column(columnDefinition = "JSON")
    private String options;

    @Column(name = "order_index", nullable = false)
    private int orderIndex;

    @Builder.Default
    @Column(name = "is_required", nullable = false)
    private boolean isRequired = false;

    @Builder.Default
    @Column(name = "is_deleted", nullable = false)
    private boolean isDeleted = false;

    public void update(TemplateSection section, String label, QuestionType questionType,
                       String options, int orderIndex, boolean isRequired) {
        this.section = section;
        this.label = label;
        this.questionType = questionType;
        this.options = options;
        this.orderIndex = orderIndex;
        this.isRequired = isRequired;
    }

    public void softDelete() { this.isDeleted = true; }
}
