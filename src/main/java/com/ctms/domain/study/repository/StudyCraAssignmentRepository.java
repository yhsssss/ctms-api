package com.ctms.domain.study.repository;

import com.ctms.domain.study.entity.StudyCraAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StudyCraAssignmentRepository extends JpaRepository<StudyCraAssignment, Long> {
    boolean existsByStudyIdAndCraId(Long studyId, Long craId);
    List<StudyCraAssignment> findByStudyId(Long studyId);
    void deleteByStudyIdAndCraId(Long studyId, Long craId);
}
