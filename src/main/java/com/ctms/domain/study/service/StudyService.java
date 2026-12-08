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
import java.util.Objects;
import java.util.regex.Pattern;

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
        if (!user.isActive()) {
            throw new BusinessException(ErrorCode.ASSIGNEE_INACTIVE);
        }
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

    /**
     * 스터디 PD 지정 — PM 멤버 중 1명. userId 가 null 이면 해제.
     * 이미 PD 단계(PD_REVIEW)에 있는 리포트는 넘길 때 PD 를 박아두지 않으므로 새 PD 에게 넘어감
     */
    @Transactional
    public void setPd(Long studyId, Long userId) {
        memberRepository.findPdOfStudy(studyId).ifPresent(current -> current.setPd(false));
        if (userId == null) return;
        StudyMember member = memberRepository.findByStudyIdAndUserId(studyId, userId)
                .filter(m -> m.getRole() == Role.PM)
                .orElseThrow(() -> new BusinessException(ErrorCode.PD_MUST_BE_PM_MEMBER));
        // 스터디당 PD 1명은 DB 유니크 키(uk_study_member_pd)로도 막혀 있어 해제를 먼저 반영
        memberRepository.flush();
        member.setPd(true);
    }

    // ── Site assignment ───────────────────────────────────────────────────────

    /** 사이트 번호 형식 — 01, 101, KR-01 처럼 스폰서가 정한 번호도 받음 */
    private static final Pattern SITE_NO_PATTERN = Pattern.compile("^[A-Z0-9-]{1,20}$");

    /**
     * 사이트를 먼저 배정하고 담당 CRA는 나중에 지정.
     * siteNo 를 비우면 번호 없이 배정됨 — PSV 단계에서는 번호가 없고, 번호는 나중에 붙일 수 있음
     */
    @Transactional
    public void assignSite(Long studyId, Long siteId, Long craId, String siteNo) {
        if (studySiteRepository.existsByStudyIdAndSiteId(studyId, siteId)) {
            throw new BusinessException(ErrorCode.SITE_ALREADY_ASSIGNED);
        }
        Study study = getById(studyId);
        Site site = siteRepository.findById(siteId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SITE_NOT_FOUND));
        if (!site.isActive()) {
            throw new BusinessException(ErrorCode.SITE_IS_INACTIVE);
        }
        if (site.isPharmacy()) {
            throw new BusinessException(ErrorCode.SITE_IS_PHARMACY);
        }
        String no = StringUtils.hasText(siteNo) ? normalizeSiteNo(siteNo) : null;
        if (no != null && studySiteRepository.existsByStudyIdAndSiteNo(studyId, no)) {
            throw new BusinessException(ErrorCode.SITE_NO_DUPLICATE);
        }
        studySiteRepository.save(StudySite.of(study, site, no, resolveStudyCra(studyId, craId)));
    }

    /**
     * 스터디 안의 다음 사이트 번호 제안값 — 숫자로만 된 번호 중 최댓값 + 1, 두 자리 (01, 02 ...).
     * 배정을 해제한 번호는 다시 쓰지 않도록 빈 자리를 채우지 않음
     */
    @Transactional(readOnly = true)
    public String suggestNextSiteNo(Long studyId) {
        int max = studySiteRepository.findSiteNosByStudyId(studyId).stream()
                .filter(no -> no != null && no.matches("\\d+"))
                .mapToInt(Integer::parseInt)
                .max().orElse(0);
        return String.format("%02d", max + 1);
    }

    /**
     * 사이트 번호 지정·변경·해제.
     * 처음 붙이는 건 언제든 허용 (PSV 리포트가 있어도) — 번호 없이 끝나는 PSV 에는 영향이 없음.
     * 이미 붙은 번호를 바꾸거나 지우는 건 SIV 이후 리포트가 생기면 거절 — 그 리포트들이 번호를 달고 있음
     */
    @Transactional
    public StudySite updateSiteNo(Long studyId, Long siteId, String siteNo) {
        StudySite studySite = studySiteRepository.findByStudyIdAndSiteIdWithSiteAndCra(studyId, siteId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SITE_NOT_ASSIGNED));
        String no = StringUtils.hasText(siteNo) ? normalizeSiteNo(siteNo) : null;
        if (Objects.equals(no, studySite.getSiteNo())) return studySite;
        if (studySite.getSiteNo() != null
                && reportRepository.existsByStudyIdAndSiteIdAndReportTypeNot(studyId, siteId, "PSV")) {
            throw new BusinessException(ErrorCode.SITE_NO_LOCKED);
        }
        if (no != null && studySiteRepository.existsByStudyIdAndSiteNo(studyId, no)) {
            throw new BusinessException(ErrorCode.SITE_NO_DUPLICATE);
        }
        studySite.changeSiteNo(no);
        return studySite;
    }

    private String normalizeSiteNo(String siteNo) {
        String no = siteNo == null ? "" : siteNo.trim().toUpperCase();
        if (!SITE_NO_PATTERN.matcher(no).matches()) {
            throw new BusinessException(ErrorCode.SITE_NO_INVALID);
        }
        return no;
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

    /** 사이트를 맡는 약국 지정 — pharmacyId 가 null 이면 해제 */
    @Transactional
    public StudySite setSitePharmacy(Long studyId, Long siteId, Long pharmacyId) {
        StudySite studySite = studySiteRepository.findByStudyIdAndSiteIdWithSiteAndCra(studyId, siteId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SITE_NOT_ASSIGNED));
        Site pharmacy = null;
        if (pharmacyId != null) {
            pharmacy = siteRepository.findById(pharmacyId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.SITE_NOT_FOUND));
            if (!pharmacy.isPharmacy()) throw new BusinessException(ErrorCode.SITE_NOT_PHARMACY);
            if (!pharmacy.isActive()) throw new BusinessException(ErrorCode.SITE_IS_INACTIVE);
        }
        studySite.setPharmacy(pharmacy);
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
        if (!cra.isActive()) {
            throw new BusinessException(ErrorCode.ASSIGNEE_INACTIVE);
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

    /**
     * IP Monitor(Unblinded) 지정 — IPMV 를 작성할 사람. 역할과 무관(ADMIN 도 가능)하지만 활성·역할 지정된 사용자만.
     * userId 가 null 이면 해제
     */
    @Transactional
    public void setIpMonitor(Long studyId, Long userId) {
        Study study = getById(studyId);
        if (userId == null) {
            study.setIpMonitor(null);
            return;
        }
        User user = userRepository.findById(userId)
                .filter(u -> u.getRole() != null && u.getRole() != Role.VIEWER)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        if (!user.isActive()) {
            throw new BusinessException(ErrorCode.ASSIGNEE_INACTIVE);
        }
        study.setIpMonitor(user);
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
