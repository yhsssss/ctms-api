package com.ctms.domain.study.entity;

import com.ctms.common.BaseEntity;
import com.ctms.domain.site.entity.Site;
import com.ctms.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "study_site",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_study_site", columnNames = {"study_id", "site_id"}),
                @UniqueConstraint(name = "uk_study_site_no", columnNames = {"study_id", "site_no"})
        })
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StudySite extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "study_id", nullable = false)
    private Study study;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "site_id", nullable = false)
    private Site site;

    /**
     * 스터디 안에서의 사이트 번호 (01, 02 ...). 같은 기관도 스터디마다 번호가 다름
     * 비어 있을 수 있음 (PSV와 같이 번호가 아직 없는 경우, 나중에 붙일수 있음)
     */
    @Column(name = "site_no", length = 20)
    private String siteNo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_cra_id")
    private User assignedCra;

    @Column(name = "pi_name", length = 100)
    private String piName;

    @Column(name = "crc_name", length = 100)
    private String crcName;

    @Column(name = "crc_phone", length = 50)
    private String crcPhone;

    @Column(name = "crc_email", length = 200)
    private String crcEmail;

    /** 이 사이트를 맡는 약국 (site.is_pharmacy) — IPMV 방문 장소 후보 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pharmacy_id")
    private Site pharmacy;

    public void setPharmacy(Site pharmacy) {
        this.pharmacy = pharmacy;
    }

    /** 담당자는 사이트의 기본값으로 시작 — 이후 스터디별로 고쳐도 사이트 쪽은 바뀌지 않음 */
    public static StudySite of(Study study, Site site, String siteNo, User assignedCra) {
        StudySite ss = new StudySite();
        ss.study       = study;
        ss.site        = site;
        ss.siteNo      = siteNo;
        ss.assignedCra = assignedCra;
        ss.piName      = site.getPiName();
        ss.crcName     = site.getCrcName();
        ss.crcPhone    = site.getCrcPhone();
        ss.crcEmail    = site.getCrcEmail();
        return ss;
    }

    /** 리포트가 생긴 뒤에는 서비스가 막음 — 승인된 PDF 머리글의 Site No. 가 바뀌면 안 되므로 */
    public void changeSiteNo(String siteNo) {
        this.siteNo = siteNo;
    }

    public void assignCra(User cra) {
        this.assignedCra = cra;
    }

    /** 스터디별 기관 담당자 정보 (PI / CRC 연락처) */
    public void updateContacts(String piName, String crcName, String crcPhone, String crcEmail) {
        this.piName   = piName;
        this.crcName  = crcName;
        this.crcPhone = crcPhone;
        this.crcEmail = crcEmail;
    }
}
