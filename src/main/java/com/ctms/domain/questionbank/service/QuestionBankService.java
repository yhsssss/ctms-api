package com.ctms.domain.questionbank.service;

import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.questionbank.entity.QuestionBank;
import com.ctms.domain.questionbank.repository.QuestionBankRepository;
import com.ctms.domain.template.service.TemplateService;
import com.ctms.domain.template.entity.AnswerType;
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
        return repository.findAllWithFields();
    }

    @Transactional(readOnly = true)
    public List<QuestionBank> getByReportType(String reportType) {
        return repository.findByReportTypeOrCommon(reportType);
    }

    @Transactional
    public QuestionBank create(String reportType, String sectionHint, String label, int orderIndex,
                               List<TemplateService.FieldInput> fields) {
        validate(fields);
        QuestionBank q = QuestionBank.builder()
                .reportType(reportType)
                .sectionHint(sectionHint)
                .label(label)
                .orderIndex(orderIndex)
                .build();
        setFields(q, fields);
        return repository.save(q);
    }

    @Transactional
    public QuestionBank update(Long id, String reportType, String sectionHint, String label, int orderIndex,
                               List<TemplateService.FieldInput> fields) {
        validate(fields);
        QuestionBank q = getById(id);
        q.update(reportType, sectionHint, label, orderIndex);
        setFields(q, fields);
        return q;
    }

    private void setFields(QuestionBank q, List<TemplateService.FieldInput> fields) {
        q.clearFields();
        fields.forEach(f -> q.addField(f.fieldLabel(), f.answerType(), f.response(), f.isRequired()));
    }

    /** 템플릿 질문 입력칸과 같은 규칙 — 최소 1개, SELECT 계열은 선택지 필수 */
    private void validate(List<TemplateService.FieldInput> fields) {
        if (fields == null || fields.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        for (TemplateService.FieldInput f : fields) {
            // 표는 열 정의를 뱅크에 둘 곳이 없어 템플릿에서 직접 만듦
            if (f.answerType() == null || f.answerType() == AnswerType.TABLE) {
                throw new BusinessException(ErrorCode.ANSWER_TYPE_INVALID);
            }
            if (f.answerType().isSelect() && (f.response() == null || f.response().isBlank())) {
                throw new BusinessException(ErrorCode.SELECT_CHOICES_REQUIRED);
            }
        }
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(getById(id));
    }

    @Transactional(readOnly = true)
    public QuestionBank getById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.QUESTION_BANK_NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public List<QuestionBank> findByIds(List<Long> ids) {
        return repository.findAllWithFieldsByIdIn(ids);
    }
}
