package com.ctms.domain.user.service;

import com.ctms.domain.user.entity.Role;
import com.ctms.domain.user.entity.RoleMapping;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PortalRoleMappingTest {

    /** schema.sql 의 기본 role_mapping 줄 그대로 — 기본값과 기대값이 어긋나면 여기서 걸린다 */
    private static final PortalRoleMapping DEFAULT = PortalRoleMapping.of(defaultRows());

    private static List<RoleMapping> defaultRows() {
        try {
            String schema = Files.readString(Path.of("schema.sql"));
            String insert = schema.substring(schema.indexOf("INSERT INTO `role_mapping`"));
            insert = insert.substring(0, insert.indexOf(";"));
            Matcher m = Pattern.compile("\\('([^']*)',\\s*'([^']*)',\\s*'([^']*)'\\)").matcher(insert);
            List<RoleMapping> rows = new ArrayList<>();
            long id = 1;
            while (m.find()) rows.add(new RoleMapping(id++, m.group(1), m.group(2), m.group(3)));
            assertEquals(14, rows.size(), "default role_mapping rows in schema.sql");
            return rows;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 2026-11-25 운영 portal 의 활성 계정 조합 (역할 | 직함) 전부 */
    @ParameterizedTest
    @CsvSource(delimiter = '|', nullValues = "NULL", value = {
            "Administrator        | Chief Clinical Officer   | ADMIN",
            "Administrator        | Chief Executive Officer  | ADMIN",
            "Administrator        | Chief Financial Officer  | ADMIN",
            "System Administrator | Chief Operating Officer  | ADMIN",
            "System Administrator | System Associate         | ADMIN",
            "User                 | ''                       | VIEWER",
            "User                 | Accounting Manager       | VIEWER",
            "User                 | BD Manager               | VIEWER",
            "User                 | CRA II                   | CRA",
            "User                 | CRA III                  | CRA",
            "User                 | Data and STAT Associate  | DM",
            "User                 | Data and STAT Manager    | DM",
            "User                 | Data Assistant           | DM",
            "User                 | Data Associate           | DM",
            "User                 | Data Manager             | DM",
            "User                 | eTMF Manager             | VIEWER",
            "User                 | MA Associate             | VIEWER",
            "User                 | MA Manager               | VIEWER",
            "User                 | Operations Associate     | VIEWER",
            "User                 | Project Assistant        | PM",
            "User                 | Project Associate        | PM",
            "User                 | Project Manager          | PM",
            "User                 | Property Manager         | VIEWER",
            "User                 | QA Manager               | VIEWER",
            "User                 | Regulatory Associate     | VIEWER",
            "User                 | Regulatory Manager       | VIEWER",
            "User                 | Safety Associate         | VIEWER",
            "User                 | Sr. Regulatory Manager   | VIEWER",
            "User                 | System Associate         | VIEWER",
            "User                 | Test User                | VIEWER",
    })
    void livePortalCombinations(String portalRole, String jobTitle, Role expected) {
        assertEquals(expected, DEFAULT.map(portalRole, jobTitle));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', nullValues = "NULL", value = {
            "User | CRA         | CRA",
            "User | CRA I       | CRA",
            "User | ' cra  ii ' | CRA",
            "User | PROJECT MANAGER | PM",
            "User | 'Data  and STAT Manager' | DM",
            "NULL | NULL        | VIEWER",
            "' administrator ' | NULL | ADMIN",
            "User | Clinical Research Associate | VIEWER",
    })
    void spacingCaseAndMissingValues(String portalRole, String jobTitle, Role expected) {
        assertEquals(expected, DEFAULT.map(portalRole, jobTitle));
    }

    @Test
    void portalRoleWinsOverJobTitle() {
        assertEquals(Role.ADMIN, DEFAULT.map("Administrator", "Project Manager"));
    }

    @Test
    void badRowsAreSkippedNotFatal() {
        PortalRoleMapping mapping = PortalRoleMapping.of(List.of(
                new RoleMapping(1L, "JOB_TITLE", "Boss", "BOSS"),           // 없는 역할
                new RoleMapping(2L, "DEPARTMENT", "Data", "DM"),            // 없는 비교 칸
                new RoleMapping(3L, " job_title ", " QA  Manager ", "pm")   // 공백·소문자도 받아 줌
        ));
        assertEquals(Role.VIEWER, mapping.map("User", "Boss"));
        assertEquals(Role.VIEWER, mapping.map("User", "Data"));
        assertEquals(Role.PM, mapping.map("User", "qa manager"));
    }

    @Test
    void emptyTableMeansEveryoneViewer() {
        PortalRoleMapping mapping = PortalRoleMapping.of(List.of());
        assertEquals(Role.VIEWER, mapping.map("Administrator", "Project Manager"));
    }
}
