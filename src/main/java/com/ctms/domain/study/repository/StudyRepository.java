package com.ctms.domain.study.repository;

import com.ctms.domain.study.entity.Study;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface StudyRepository extends JpaRepository<Study, Long> {
    boolean existsByProtocolNo(String protocolNo);
    boolean existsByProtocolNoAndIdNot(String protocolNo, Long id);
    boolean existsByProjectCd(String projectCd);
    boolean existsByProjectCdAndIdNot(String projectCd, Long id);
    Optional<Study> findByProtocolNo(String protocolNo);
}
