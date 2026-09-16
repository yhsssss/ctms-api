package com.ctms.domain.report.service;

import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.report.entity.Report;
import com.ctms.domain.report.entity.ReportAction;
import com.ctms.domain.report.entity.ReportHistory;
import com.ctms.domain.report.entity.ReportStatus;
import com.ctms.domain.report.repository.ReportHistoryRepository;
import com.ctms.domain.user.entity.User;
import com.ctms.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 리포트 감사 추적 기록.
 *
 * 상태를 바꾸는 모든 경로는 여기를 거쳐야 함. {@code fromStatus}는 전이가 일어나기 <em>전에</em>
 * 읽어둔 값이어야 하므로, 호출부는 엔티티 메서드를 부르기 전에 {@code report.getStatus()}를 잡아둠.
 */
@Service
@RequiredArgsConstructor
public class ReportHistoryService {

    private final ReportHistoryRepository historyRepository;
    private final UserRepository userRepository;

    @Transactional
    public void record(Report report, Long actorId, ReportAction action,
                       ReportStatus fromStatus, ReportStatus toStatus, String commentText) {
        User actor = userRepository.findById(actorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        historyRepository.save(
                ReportHistory.of(report, actor, action, fromStatus, toStatus, commentText));
    }

    @Transactional(readOnly = true)
    public List<ReportHistory> getHistory(Long reportId) {
        return historyRepository.findByReportId(reportId);
    }
}
