package com.ctms.domain.report.service;

import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.report.entity.Report;
import com.ctms.domain.report.entity.ReportComment;
import com.ctms.domain.report.entity.ReportStatus;
import com.ctms.domain.report.repository.ReportCommentRepository;
import com.ctms.domain.report.repository.ReportRepository;
import com.ctms.domain.user.entity.Role;
import com.ctms.domain.user.entity.User;
import com.ctms.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;


@Service
@RequiredArgsConstructor
public class ReportCommentService {

    private final ReportCommentRepository commentRepository;
    private final ReportRepository reportRepository;
    private final UserRepository userRepository;
    private final ReportService reportService;

    @Transactional(readOnly = true)
    public List<ReportComment> list(Long reportId, Long actorId) {
        reportService.requireReviewAccess(reportId, actorId);
        return commentRepository.findByReportId(reportId);
    }

    @Transactional
    public ReportComment add(Long reportId, Long actorId, String content) {
        if (content == null || content.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        reportService.requireReviewAccess(reportId, actorId);
        Report report = reportRepository.findById(reportId)
                .orElseThrow(() -> new BusinessException(ErrorCode.REPORT_NOT_FOUND));
        requireNotApproved(report);

        User author = userRepository.findById(actorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        return commentRepository.save(ReportComment.of(report, author, content.trim()));
    }

    @Transactional
    public void delete(Long commentId, Long actorId) {
        ReportComment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new BusinessException(ErrorCode.COMMENT_NOT_FOUND));
        reportService.requireReviewAccess(comment.getReport().getId(), actorId);
        requireNotApproved(comment.getReport());

        User actor = userRepository.findById(actorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        // 남의 코멘트를 지울 수 있으면 대화 기록이 아니게 됨
        if (!comment.getAuthor().getId().equals(actorId) && actor.getRole() != Role.ADMIN) {
            throw new BusinessException(ErrorCode.COMMENT_NOT_AUTHOR);
        }
        comment.softDelete(actorId);
    }

    /** 승인본은 확정된 문서라 코멘트도 더 붙지 않음 */
    private void requireNotApproved(Report report) {
        if (report.getStatus() == ReportStatus.APPROVED) {
            throw new BusinessException(ErrorCode.REPORT_STATUS_INVALID);
        }
    }
}
