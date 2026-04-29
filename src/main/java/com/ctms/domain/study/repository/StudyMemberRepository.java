package com.ctms.domain.study.repository;

import com.ctms.domain.study.entity.StudyMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface StudyMemberRepository extends JpaRepository<StudyMember, Long> {
    boolean existsByStudyIdAndUserId(Long studyId, Long userId);
    void deleteByStudyIdAndUserId(Long studyId, Long userId);

    @Query("SELECT m FROM StudyMember m JOIN FETCH m.user WHERE m.study.id = :studyId ORDER BY m.role, m.user.name")
    List<StudyMember> findByStudyIdWithUser(Long studyId);
}
