package com.ctms.domain.questionbank.service;

import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.questionbank.entity.QuestionBank;
import com.ctms.domain.questionbank.repository.QuestionBankRepository;
import com.ctms.domain.template.entity.AnswerType;
import com.ctms.domain.template.entity.TemplateQuestionField;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class QuestionBankService {

    private final QuestionBankRepository repository;

    @Transactional(readOnly = true)
    public List<QuestionBank> getAll() {
        return repository.findAllByOrderByReportTypeAscOrderIndexAsc();
    }

    @Transactional(readOnly = true)
    public List<QuestionBank> getByReportType(String reportType) {
        return repository.findByReportTypeOrCommon(reportType);
    }

    @Transactional
    public QuestionBank create(String reportType, String sectionHint, String label,
                               AnswerType answerType, String response, boolean isRequired, int orderIndex) {
        validate(answerType, response);
        return repository.save(QuestionBank.builder()
                .reportType(reportType)
                .sectionHint(sectionHint)
                .label(label)
                .answerType(answerType)
                .response(TemplateQuestionField.normalizeResponse(answerType, response))
                .isRequired(isRequired)
                .orderIndex(orderIndex)
                .build());
    }

    @Transactional
    public QuestionBank update(Long id, String reportType, String sectionHint, String label,
                               AnswerType answerType, String response, boolean isRequired, int orderIndex) {
        validate(answerType, response);
        QuestionBank q = getById(id);
        q.update(reportType, sectionHint, label, answerType, response, isRequired, orderIndex);
        return q;
    }

    private void validate(AnswerType answerType, String response) {
        if (answerType == null) {
            throw new BusinessException(ErrorCode.ANSWER_TYPE_INVALID);
        }
        if (answerType.isSelect() && (response == null || response.isBlank())) {
            throw new BusinessException(ErrorCode.SELECT_CHOICES_REQUIRED);
        }
    }

    @Transactional
    public void delete(Long id) {
        repository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public QuestionBank getById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.QUESTION_BANK_NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public List<QuestionBank> findByIds(List<Long> ids) {
        return repository.findAllById(ids);
    }
}
