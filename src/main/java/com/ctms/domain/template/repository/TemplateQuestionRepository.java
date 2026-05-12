package com.ctms.domain.template.repository;

import com.ctms.domain.template.entity.TemplateQuestion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TemplateQuestionRepository extends JpaRepository<TemplateQuestion, Long> {
    List<TemplateQuestion> findByTemplateIdAndIsDeletedFalseOrderByOrderIndex(Long templateId);
    List<TemplateQuestion> findBySectionIdAndIsDeletedFalseOrderByOrderIndex(Long sectionId);
    int countByTemplateIdAndIsDeletedFalse(Long templateId);
}
