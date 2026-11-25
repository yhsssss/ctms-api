package com.ctms.domain.user.service;

import com.ctms.domain.user.entity.Role;
import com.ctms.domain.user.entity.RoleMapping;
import lombok.extern.slf4j.Slf4j;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * portal 역할·직함 → CTMS 자동 역할. 규칙은 DB {@code role_mapping} 표에 있고 SQL 로 고친다 (2026-11-25).
 * <ol>
 *   <li>match_field = PORTAL_ROLE 인 줄에 portal 역할이 맞으면 그 역할</li>
 *   <li>아니면 match_field = JOB_TITLE 인 줄에 직함이 맞으면 그 역할</li>
 *   <li>어디에도 안 맞으면 VIEWER</li>
 * </ol>
 * 비교할 때 앞뒤 공백·여러 칸 공백·대소문자는 무시한다. 알 수 없는 match_field·역할 이름이 든 줄은 건너뛰고 경고만 남긴다.
 * 관리자가 CTMS 에서 지정한 역할이 있으면 그쪽이 우선이다 ({@code User.roleOverride}).
 */
@Slf4j
public final class PortalRoleMapping {

    public static final String PORTAL_ROLE = "PORTAL_ROLE";
    public static final String JOB_TITLE = "JOB_TITLE";
    public static final Role DEFAULT_ROLE = Role.VIEWER;

    private final Map<String, Role> byPortalRole;
    private final Map<String, Role> byJobTitle;

    private PortalRoleMapping(Map<String, Role> byPortalRole, Map<String, Role> byJobTitle) {
        this.byPortalRole = byPortalRole;
        this.byJobTitle = byJobTitle;
    }

    /** 표의 줄들로 매핑을 만든다. 잘못된 줄은 빼고 경고 */
    public static PortalRoleMapping of(List<RoleMapping> rows) {
        Map<String, Role> byPortalRole = new HashMap<>();
        Map<String, Role> byJobTitle = new HashMap<>();
        for (RoleMapping row : rows) {
            Role role = parseRole(row.getRole());
            String field = row.getMatchField() == null ? "" : row.getMatchField().trim().toUpperCase(Locale.ROOT);
            Map<String, Role> target = switch (field) {
                case PORTAL_ROLE -> byPortalRole;
                case JOB_TITLE -> byJobTitle;
                default -> null;
            };
            if (role == null || target == null) {
                log.warn("role_mapping id={} skipped: match_field='{}', role='{}' (expected PORTAL_ROLE/JOB_TITLE and {})",
                        row.getId(), row.getMatchField(), row.getRole(), List.of(Role.values()));
                continue;
            }
            Role previous = target.put(normalize(row.getMatchValue()), role);
            if (previous != null && previous != role) {
                log.warn("role_mapping id={}: '{}' {} is listed twice ({} / {}), using {}",
                        row.getId(), row.getMatchValue(), field, previous, role, role);
            }
        }
        return new PortalRoleMapping(byPortalRole, byJobTitle);
    }

    public Role map(String portalRole, String jobTitle) {
        Role byRole = byPortalRole.get(normalize(portalRole));
        if (byRole != null) {
            return byRole;
        }
        return byJobTitle.getOrDefault(normalize(jobTitle), DEFAULT_ROLE);
    }

    private static Role parseRole(String value) {
        if (value == null) return null;
        try {
            return Role.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    static String normalize(String value) {
        return value == null ? "" : value.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
