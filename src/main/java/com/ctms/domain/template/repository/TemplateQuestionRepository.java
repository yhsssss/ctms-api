package com.ctms.domain.template.repository;

import com.ctms.domain.template.entity.TemplateQuestion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TemplateQuestionRepository extends JpaRepository<TemplateQuestion, Long> {
    List<TemplateQuestion> findByTemplateIdAndIsDeletedFalseOrderByOrderIndex(Long templateId);
    List<TemplateQuestion> findBySectionIdAndIsDeletedFalseOrderByOrderIndex(Long sectionId);
    int countByTemplateIdAndIsDeletedFalse(Long templateId);
    boolean existsBySectionIdAndIsDeletedFalse(Long sectionId);

    /** 섹션을 지우기 전에 — 소프트 삭제된 질문도 행이 남아 섹션 FK 를 잡고 있음 */
    @Modifying
    @Query("UPDATE TemplateQuestion q SET q.section = null WHERE q.section.id = :sectionId AND q.isDeleted = true")
    int detachDeletedFromSection(@Param("sectionId") Long sectionId);
}
