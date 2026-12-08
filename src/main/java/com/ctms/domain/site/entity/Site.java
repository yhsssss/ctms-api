package com.ctms.domain.site.entity;

import com.ctms.common.BaseEntity;
import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "site")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor
public class Site extends BaseEntity {

    public static final String STATUS_ACTIVE   = "active";
    public static final String STATUS_INACTIVE = "inactive";
    public static final String STAGE_CANDIDATE = "CANDIDATE";
    public static final String STAGE_OFFICIAL  = "OFFICIAL";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "site_name", nullable = false, length = 300)
    private String siteName;

    @Column(name = "site_address", length = 500)
    private String siteAddress;

    /** 기본 담당자 — 스터디에 배정할 때 study_site 로 복사되고, 그 뒤로는 스터디별로 따로 고침 */
    @Column(name = "pi_name", length = 100)
    private String piName;

    @Column(name = "crc_name", length = 100)
    private String crcName;

    @Column(name = "crc_phone", length = 50)
    private String crcPhone;

    @Column(name = "crc_email", length = 200)
    private String crcEmail;

    /** 약국 — 스터디 사이트로 배정하지 않고 study_site.pharmacy 로 연결. PI 없음 */
    @Builder.Default
    @Column(name = "is_pharmacy", nullable = false)
    private boolean pharmacy = false;

    @Builder.Default
    @Column(nullable = false, length = 20)
    private String stage = STAGE_CANDIDATE;

    @Builder.Default
    @Column(nullable = false, length = 20)
    private String status = STATUS_ACTIVE;

    public void update(String siteName, String siteAddress, boolean pharmacy) {
        this.siteName    = siteName;
        this.siteAddress = siteAddress;
        this.pharmacy    = pharmacy;
        if (pharmacy) this.piName = null;
    }

    public void updateContacts(String piName, String crcName, String crcPhone, String crcEmail) {
        this.piName   = pharmacy ? null : piName;
        this.crcName  = crcName;
        this.crcPhone = crcPhone;
        this.crcEmail = crcEmail;
    }

    /** Stage : Candidate → Official | 되돌리기는 불가함. 사이트 번호는 스터디 배정 시 study_site 에 붙음 */
    public void promote() {
        if (isOfficial()) {
            throw new BusinessException(ErrorCode.SITE_ALREADY_OFFICIAL);
        }
        this.stage = STAGE_OFFICIAL;
    }

    public boolean isOfficial() { return STAGE_OFFICIAL.equals(this.stage); }

    public void activate()   { this.status = STATUS_ACTIVE; }
    public void inactivate() { this.status = STATUS_INACTIVE; }

    public boolean isActive() { return STATUS_ACTIVE.equals(this.status); }
}
