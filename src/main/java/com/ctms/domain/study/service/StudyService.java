package com.ctms.domain.study.service;

import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.study.entity.Study;
import com.ctms.domain.study.entity.StudyCraAssignment;
import com.ctms.domain.study.repository.StudyCraAssignmentRepository;
import com.ctms.domain.study.repository.StudyRepository;
import com.ctms.domain.user.entity.Role;
import com.ctms.domain.user.entity.User;
import com.ctms.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class StudyService {

    private final StudyRepository studyRepository;
    private final StudyCraAssignmentRepository assignmentRepository;
    private final UserRepository userRepository;

    @Transactional
    public Study createStudy(String protocolNo, String title, String sponsor, String projectCd,
                             String drug, String indication, String studyPopulation, String comments) {
        if (studyRepository.existsByProtocolNo(protocolNo)) {
            throw new BusinessException(ErrorCode.STUDY_PROTOCOL_NO_DUPLICATE);
        }
        if (StringUtils.hasText(projectCd) && studyRepository.existsByProjectCd(projectCd)) {
            throw new BusinessException(ErrorCode.STUDY_PROJECT_CD_DUPLICATE);
        }
        return studyRepository.save(Study.builder()
                .protocolNo(protocolNo).title(title).sponsor(sponsor).projectCd(projectCd)
                .drug(drug).indication(indication).studyPopulation(studyPopulation)
                .comments(comments).build());
    }

    @Transactional
    public Study updateStudy(Long studyId, String protocolNo, String title, String sponsor,
                             String projectCd, String drug, String indication,
                             String studyPopulation, String comments) {
        Study study = getById(studyId);

        if (studyRepository.existsByProtocolNoAndIdNot(protocolNo, studyId)) {
            throw new BusinessException(ErrorCode.STUDY_PROTOCOL_NO_DUPLICATE);
        }
        if (StringUtils.hasText(projectCd) && studyRepository.existsByProjectCdAndIdNot(projectCd, studyId)) {
            throw new BusinessException(ErrorCode.STUDY_PROJECT_CD_DUPLICATE);
        }

        study.update(protocolNo, title, sponsor, projectCd, drug, indication, studyPopulation, comments);
        return study;
    }

    @Transactional
    public Study toggleStatus(Long studyId) {
        Study study = getById(studyId);
        if ("active".equals(study.getStatus())) {
            study.close();
        } else {
            study.activate();
        }
        return study;
    }

    @Transactional
    public void assignCra(Long studyId, Long craId, Long assignedById) {
        if (assignmentRepository.existsByStudyIdAndCraId(studyId, craId)) {
            throw new BusinessException(ErrorCode.CRA_ALREADY_ASSIGNED);
        }
        Study study = getById(studyId);
        User cra = userRepository.findById(craId)
                .filter(u -> u.getRole() == Role.CRA)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        User assignedBy = userRepository.findById(assignedById)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        assignmentRepository.save(StudyCraAssignment.of(study, cra, assignedBy));
    }

    @Transactional
    public void removeCra(Long studyId, Long craId) {
        assignmentRepository.deleteByStudyIdAndCraId(studyId, craId);
    }

    @Transactional(readOnly = true)
    public List<User> getAssignedCras(Long studyId) {
        return assignmentRepository.findByStudyId(studyId).stream()
                .map(StudyCraAssignment::getCra)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Study> getAll() {
        return studyRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Study getById(Long studyId) {
        return studyRepository.findById(studyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.STUDY_NOT_FOUND));
    }
}
