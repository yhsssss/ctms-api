package com.ctms.domain.questionbank.repository;

import com.ctms.domain.questionbank.entity.QuestionBank;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/** 응답 매핑이 트랜잭션 밖에서 fields 를 읽으므로 목록 조회는 모두 fields 를 fetch join 함 */
public interface QuestionBankRepository extends JpaRepository<QuestionBank, Long> {

    // 해당 reportType + 공통(null) 질문 모두 반환, orderIndex 순
    @Query("SELECT DISTINCT q FROM QuestionBank q LEFT JOIN FETCH q.fields " +
           "WHERE q.reportType = :reportType OR q.reportType IS NULL ORDER BY q.reportType ASC, q.orderIndex ASC")
    List<QuestionBank> findByReportTypeOrCommon(@Param("reportType") String reportType);

    // 전체 목록 (관리 화면용)
    @Query("SELECT DISTINCT q FROM QuestionBank q LEFT JOIN FETCH q.fields ORDER BY q.reportType ASC, q.orderIndex ASC")
    List<QuestionBank> findAllWithFields();

    @Query("SELECT DISTINCT q FROM QuestionBank q LEFT JOIN FETCH q.fields WHERE q.id IN :ids")
    List<QuestionBank> findAllWithFieldsByIdIn(@Param("ids") List<Long> ids);
}
