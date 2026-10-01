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
                             String drug, String studyPopulation, String comments) {
        if (studyRepository.existsByProtocolNo(protocolNo)) {
            throw new BusinessException(ErrorCode.STUDY_PROTOCOL_NO_DUPLICATE);
        }
        if (StringUtils.hasText(projectCd) && studyRepository.existsByProjectCd(projectCd)) {
            throw new BusinessException(ErrorCode.STUDY_PROJECT_CD_DUPLICATE);
        }
        return studyRepository.save(Study.builder()
                .protocolNo(protocolNo).title(title).sponsor(sponsor).projectCd(projectCd)
                .drug(drug).studyPopulation(studyPopulation)
                .comments(comments).build());
    }

    @Transactional
    public Study updateStudy(Long studyId, String protocolNo, String title, String sponsor,
                             String projectCd, String drug,
                             String studyPopulation, String comments) {
        Study study = getById(studyId);
        if (studyRepository.existsByProtocolNoAndIdNot(protocolNo, studyId)) {
            throw new BusinessException(ErrorCode.STUDY_PROTOCOL_NO_DUPLICATE);
        }
        if (StringUtils.hasText(projectCd) && studyRepository.existsByProjectCdAndIdNot(projectCd, studyId)) {
            throw new BusinessException(ErrorCode.STUDY_PROJECT_CD_DUPLICATE);
        }
        study.update(protocolNo, title, sponsor, projectCd, drug, studyPopulation, comments);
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
        if (studySiteRepository.existsByStudyIdAndAssignedCraId(studyId, userId)) {
            throw new BusinessException(ErrorCode.CRA_HAS_ASSIGNED_SITES);
        }
        memberRepository.deleteByStudyIdAndUserId(studyId, userId);
    }

    @Transactional(readOnly = true)
    public List<StudyMember> getMembers(Long studyId) {
        return memberRepository.findByStudyIdWithUser(studyId);
    }

    // ── Site assignment ───────────────────────────────────────────────────────

    /** 사이트를 먼저 배정하고 담당 CRA는 나중에 지정 */
    @Transactional
    public void assignSite(Long studyId, Long siteId, Long craId) {
        if (studySiteRepository.existsByStudyIdAndSiteId(studyId, siteId)) {
            throw new BusinessException(ErrorCode.SITE_ALREADY_ASSIGNED);
        }
        Study study = getById(studyId);
        Site site = siteRepository.findById(siteId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SITE_NOT_FOUND));
        if (!site.isActive()) {
            throw new BusinessException(ErrorCode.SITE_IS_INACTIVE);
        }
        studySiteRepository.save(StudySite.of(study, site, resolveStudyCra(studyId, craId)));
    }

    /** 담당 CRA 지정·교체. craId가 null이면 담당 해제 */
    @Transactional
    public StudySite assignCraToSite(Long studyId, Long siteId, Long craId) {
        StudySite studySite = studySiteRepository.findByStudyIdAndSiteIdWithSiteAndCra(studyId, siteId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SITE_NOT_ASSIGNED));
        studySite.assignCra(resolveStudyCra(studyId, craId));
        return studySite;
    }

    /** PI, CRC 정보 업데이트 */
    @Transactional
    public StudySite updateSiteContacts(Long studyId, Long siteId, String piName,
                                        String crcName, String crcPhone, String crcEmail) {
        StudySite studySite = studySiteRepository.findByStudyIdAndSiteIdWithSiteAndCra(studyId, siteId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SITE_NOT_ASSIGNED));
        studySite.updateContacts(piName, crcName, crcPhone, crcEmail);
        return studySite;
    }

    /** 담당으로 지정 가능한 CRA인지 확인 — 스터디 멤버로 배정된 CRA만 허용 */
    private User resolveStudyCra(Long studyId, Long craId) {
        if (craId == null) return null;
        User cra = userRepository.findById(craId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        if (cra.getRole() != Role.CRA || !memberRepository.existsByStudyIdAndUserId(studyId, craId)) {
            throw new BusinessException(ErrorCode.CRA_NOT_STUDY_MEMBER);
        }
        return cra;
    }

    @Transactional
    public void unassignSite(Long studyId, Long siteId) {
        studySiteRepository.deleteByStudyIdAndSiteId(studyId, siteId);
    }

    @Transactional(readOnly = true)
    public List<StudySite> getAssignedSites(Long studyId) {
        return studySiteRepository.findByStudyIdWithSiteAndCra(studyId);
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
