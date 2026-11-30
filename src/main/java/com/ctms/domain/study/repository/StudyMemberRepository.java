package com.ctms.domain.study.repository;

import com.ctms.domain.study.entity.StudyMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StudyMemberRepository extends JpaRepository<StudyMember, Long> {
    boolean existsByStudyIdAndUserId(Long studyId, Long userId);

    /** 이 사용자가 멤버로 속한 스터디 id 목록 — CRA 리포트 열람 범위 */
    @Query("SELECT m.study.id FROM StudyMember m WHERE m.user.id = :userId")
    List<Long> findStudyIdsByUserId(@Param("userId") Long userId);
    void deleteByStudyIdAndUserId(Long studyId, Long userId);

    Optional<StudyMember> findByStudyIdAndUserId(Long studyId, Long userId);

    /** 스터디의 PD — 없을 수 있음 (지정 전) */
    @Query("SELECT m FROM StudyMember m JOIN FETCH m.user WHERE m.study.id = :studyId AND m.pd = true")
    Optional<StudyMember> findPdOfStudy(@Param("studyId") Long studyId);

    List<StudyMember> findByStudyId(Long studyId);

    @Query("SELECT m FROM StudyMember m JOIN FETCH m.user WHERE m.study.id = :studyId ORDER BY m.role, m.user.name")
    List<StudyMember> findByStudyIdWithUser(Long studyId);

    @Query("SELECT m FROM StudyMember m JOIN FETCH m.study s "
         + "WHERE m.user.id = :userId ORDER BY s.protocolNo")
    List<StudyMember> findByUserIdWithStudy(@Param("userId") Long userId);
}
