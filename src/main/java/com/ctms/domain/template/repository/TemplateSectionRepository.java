package com.ctms.domain.template.repository;

import com.ctms.domain.template.entity.TemplateSection;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TemplateSectionRepository extends JpaRepository<TemplateSection, Long> {
    List<TemplateSection> findByTemplateIdOrderByOrderIndex(Long templateId);
}
