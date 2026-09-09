package com.ctms.domain.site.entity;

import com.ctms.common.BaseEntity;
import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "site",
        uniqueConstraints = @UniqueConstraint(name = "uk_site_cd", columnNames = {"site_cd"}))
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

    @Column(name = "site_cd", length = 100)
    private String siteCd;

    @Column(name = "site_name", nullable = false, length = 300)
    private String siteName;

    @Column(name = "site_address", length = 500)
    private String siteAddress;

    @Column(name = "pi_name", length = 100)
    private String piName;

    @Builder.Default
    @Column(nullable = false, length = 20)
    private String stage = STAGE_CANDIDATE;

    @Builder.Default
    @Column(nullable = false, length = 20)
    private String status = STATUS_ACTIVE;

    public void update(String siteName, String siteAddress, String piName) {
        this.siteName    = siteName;
        this.siteAddress = siteAddress;
        this.piName      = piName;
    }

    /** Stage : Candidate → Official | 되돌리기는 불가함 */
    public void promote(String siteCd) {
        if (isOfficial()) {
            throw new BusinessException(ErrorCode.SITE_ALREADY_OFFICIAL);
        }
        this.siteCd = siteCd;
        this.stage  = STAGE_OFFICIAL;
    }

    public boolean isOfficial() { return STAGE_OFFICIAL.equals(this.stage); }

    public void activate()   { this.status = STATUS_ACTIVE; }
    public void inactivate() { this.status = STATUS_INACTIVE; }

    public boolean isActive() { return STATUS_ACTIVE.equals(this.status); }
}
