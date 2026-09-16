package com.ctms.domain.template.repository;

import com.ctms.domain.template.entity.TemplateQuestionField;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TemplateQuestionFieldRepository extends JpaRepository<TemplateQuestionField, Long> {

    List<TemplateQuestionField> findByQuestionIdAndIsDeletedFalseOrderByOrderIndex(Long questionId);

    /** 질문 여러 개의 입력칸을 한 번에 — 템플릿 렌더링 시 질문당 쿼리(N+1)를 피함 */
    List<TemplateQuestionField> findByQuestionIdInAndIsDeletedFalseOrderByQuestionIdAscOrderIndexAsc(
            List<Long> questionIds);

    /** 템플릿 전체의 살아있는 입력칸 (필수 답변 검증용) */
    @Query("""
           SELECT f FROM TemplateQuestionField f
           JOIN FETCH f.question q
           WHERE q.template.id = :templateId AND q.isDeleted = false AND f.isDeleted = false
           ORDER BY q.orderIndex, f.orderIndex
           """)
    List<TemplateQuestionField> findActiveByTemplateId(@Param("templateId") Long templateId);

    /** 템플릿 삭제 시 하드 삭제용 — 소프트 삭제된 것까지 전부 */
    @Query("SELECT f FROM TemplateQuestionField f WHERE f.question.template.id = :templateId")
    List<TemplateQuestionField> findAllByTemplateId(@Param("templateId") Long templateId);
}
