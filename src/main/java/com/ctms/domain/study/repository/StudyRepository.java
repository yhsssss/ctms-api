package com.ctms.domain.study.repository;

import com.ctms.domain.study.entity.Study;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StudyRepository extends JpaRepository<Study, Long> {
    boolean existsByProtocolNo(String protocolNo);
    boolean existsByProtocolNoAndIdNot(String protocolNo, Long id);
    boolean existsByProjectCd(String projectCd);
    boolean existsByProjectCdAndIdNot(String projectCd, Long id);
    Optional<Study> findByProtocolNo(String protocolNo);

    // 응답에 IP Monitor 이름이 실림 — 트랜잭션 밖(컨트롤러)에서 지연 로딩하지 않도록 같이 읽음
    @Override
    @EntityGraph(attributePaths = "ipMonitor")
    List<Study> findAll();

    @Override
    @EntityGraph(attributePaths = "ipMonitor")
    Optional<Study> findById(Long id);

    /** 이 사람이 IP Monitor 인 스터디 — IPMV 작성·열람 범위 */
    @Query("SELECT s.id FROM Study s WHERE s.ipMonitor.id = :userId")
    List<Long> findIdsByIpMonitorId(@Param("userId") Long userId);
}
