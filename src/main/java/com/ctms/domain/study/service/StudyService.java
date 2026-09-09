package com.ctms.domain.study.service;

import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.ctms.domain.report.repository.ReportRepository;
import com.ctms.domain.site.entity.Site;
import com.ctms.domain.site.repository.SiteRepository;
import com.ctms.domain.study.entity.Study;
import com.ctms.domain.study.entity.StudyMember;
import com.ctms.domain.study.entity.StudySite;
import com.ctms.domain.study.repository.StudyMemberRepository;
import com.ctms.domain.study.repository.StudyRepository;
import com.ctms.domain.study.repository.StudySiteRepository;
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

    private final StudyRepository       studyRepository;
    private final StudyMemberRepository memberRepository;
    private final StudySiteRepository   studySiteRepository;
    private final SiteRepository        siteRepository;
    private final UserRepository        userRepository;
    private final ReportRepository      reportRepository;

    // ── Study CRUD ────────────────────────────────────────────────────────────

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
    public void deleteStudy(Long studyId) {
        getById(studyId); // 존재 확인
        if (studySiteRepository.existsByStudyId(studyId))
            throw new BusinessException(ErrorCode.STUDY_HAS_SITES);
        if (reportRepository.existsByStudyId(studyId))
            throw new BusinessException(ErrorCode.STUDY_HAS_REPORTS);
        memberRepository.deleteAll(memberRepository.findByStudyIdWithUser(studyId));
        studyRepository.deleteById(studyId);
    }

    @Transactional
    public Study toggleStatus(Long studyId) {
        Study study = getById(studyId);
        if ("active".equals(study.getStatus())) study.close();
        else study.activate();
        return study;
    }

    // ── Member assignment ─────────────────────────────────────────────────────

    @Transactional
    public void assignMember(Long studyId, Long userId) {
        if (memberRepository.existsByStudyIdAndUserId(studyId, userId)) {
            throw new BusinessException(ErrorCode.MEMBER_ALREADY_ASSIGNED);
        }
        Study study = getById(studyId);
        User user = userRepository.findById(userId)
                .filter(u -> u.getRole() == Role.PM || u.getRole() == Role.CRA)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        memberRepository.save(StudyMember.of(study, user));
    }

    @Transactional
    public void removeMember(Long studyId, Long userId) {
        memberRepository.deleteByStudyIdAndUserId(studyId, userId);
    }

    @Transactional(readOnly = true)
    public List<StudyMember> getMembers(Long studyId) {
        return memberRepository.findByStudyIdWithUser(studyId);
    }

    // ── Site assignment ───────────────────────────────────────────────────────

    @Transactional
    public void assignSite(Long studyId, Long siteId) {
        if (studySiteRepository.existsByStudyIdAndSiteId(studyId, siteId)) {
            throw new BusinessException(ErrorCode.SITE_ALREADY_ASSIGNED);
        }
        Study study = getById(studyId);
        Site site = siteRepository.findById(siteId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SITE_NOT_FOUND));
        if (!site.isActive()) {
            throw new BusinessException(ErrorCode.SITE_IS_INACTIVE);
        }
        studySiteRepository.save(StudySite.of(study, site));
    }

    @Transactional
    public void unassignSite(Long studyId, Long siteId) {
        studySiteRepository.deleteByStudyIdAndSiteId(studyId, siteId);
    }

    @Transactional(readOnly = true)
    public List<Site> getAssignedSites(Long studyId) {
        return studySiteRepository.findSitesByStudyId(studyId);
    }

    // ── Queries ───────────────────────────────────────────────────────────────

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
