package com.ctms.domain.questionbank.repository;

import com.ctms.domain.questionbank.entity.QuestionBank;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface QuestionBankRepository extends JpaRepository<QuestionBank, Long> {

    // 해당 reportType + 공통(null) 질문 모두 반환, orderIndex 순
    @Query("SELECT q FROM QuestionBank q WHERE q.reportType = :reportType OR q.reportType IS NULL ORDER BY q.reportType ASC, q.orderIndex ASC")
    List<QuestionBank> findByReportTypeOrCommon(@Param("reportType") String reportType);

    // 전체 목록 (관리 화면용)
    List<QuestionBank> findAllByOrderByReportTypeAscOrderIndexAsc();
}
