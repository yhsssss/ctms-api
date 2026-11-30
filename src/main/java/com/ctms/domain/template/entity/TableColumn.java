package com.ctms.domain.template.entity;

import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * TABLE 입력칸의 열 하나 — 템플릿에서 정하고, 리포트에서는 행을 추가하며 채움.
 * 예) Subject No.(TEXT) · Random Code(TEXT) · V2/V3/V4(SELECT: X, N/A) · Comments(TEXTAREA)
 *
 * key 는 저장된 행에서 칸을 찾는 이름(c1, c2 …). 열 순서대로 서버가 다시 매김 —
 * 리포트가 쓰는 템플릿 버전은 잠기므로 열을 고칠 때 이미 저장된 답변이 어긋날 일이 없음
 */
public record TableColumn(String key, String label, String type, List<String> choices) {

    public static final String TEXT = "TEXT";
    public static final String SELECT = "SELECT";
    public static final String TEXTAREA = "TEXTAREA";

    // 열 정의에 항목이 늘어도 예전에 저장된 JSON 을 읽을 수 있도록 모르는 항목은 무시
    private static final ObjectMapper JSON = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    /** 저장 JSON 에 "select" 항목으로 새지 않도록 직렬화에서 뺌 */
    @JsonIgnore
    public boolean isSelect() { return SELECT.equals(type); }

    /** 저장된 JSON → 열 목록. 비어 있으면 빈 목록 */
    public static List<TableColumn> parse(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return JSON.readValue(json, new TypeReference<List<TableColumn>>() {});
        } catch (JsonProcessingException e) {
            throw new BusinessException(ErrorCode.TABLE_COLUMNS_INVALID);
        }
    }

    /**
     * 화면에서 받은 열을 검사하고 key 를 c1, c2 … 로 다시 매겨 JSON 으로.
     * 열 이름이 비었거나, 모르는 종류이거나, SELECT 인데 선택지가 없으면 거부
     */
    public static String normalize(List<TableColumn> columns) {
        if (columns == null || columns.isEmpty()) {
            throw new BusinessException(ErrorCode.TABLE_COLUMNS_INVALID);
        }
        List<TableColumn> out = new ArrayList<>();
        for (int i = 0; i < columns.size(); i++) {
            TableColumn c = columns.get(i);
            String label = c.label() != null ? c.label().trim() : "";
            String type = c.type() != null ? c.type() : TEXT;
            if (label.isEmpty() || !List.of(TEXT, SELECT, TEXTAREA).contains(type)) {
                throw new BusinessException(ErrorCode.TABLE_COLUMNS_INVALID);
            }
            List<String> choices = SELECT.equals(type) && c.choices() != null
                    ? c.choices().stream().map(String::trim).filter(s -> !s.isEmpty()).toList()
                    : List.of();
            if (SELECT.equals(type) && choices.isEmpty()) {
                throw new BusinessException(ErrorCode.SELECT_CHOICES_REQUIRED);
            }
            out.add(new TableColumn("c" + (i + 1), label, type, choices));
        }
        try {
            return JSON.writeValueAsString(out);
        } catch (JsonProcessingException e) {
            throw new BusinessException(ErrorCode.TABLE_COLUMNS_INVALID);
        }
    }

    /**
     * 리포트에서 받은 행들을 검사해 정리한 JSON 으로. 칸이 모두 빈 행은 버리고, 남는 행이 없으면 null(미입력).
     * 모르는 열이나 선택지에 없는 값은 거부
     */
    public static String normalizeRows(List<TableColumn> columns, String raw) {
        List<Map<String, String>> rows;
        try {
            rows = JSON.readValue(raw, new TypeReference<List<Map<String, String>>>() {});
        } catch (JsonProcessingException e) {
            throw new BusinessException(ErrorCode.ANSWER_VALUE_INVALID);
        }
        Map<String, TableColumn> byKey = new LinkedHashMap<>();
        columns.forEach(c -> byKey.put(c.key(), c));

        List<Map<String, String>> kept = new ArrayList<>();
        for (Map<String, String> row : rows) {
            Map<String, String> clean = new LinkedHashMap<>();
            for (Map.Entry<String, String> cell : row.entrySet()) {
                TableColumn col = byKey.get(cell.getKey());
                if (col == null) throw new BusinessException(ErrorCode.ANSWER_VALUE_INVALID);
                String v = cell.getValue() != null ? cell.getValue().trim() : "";
                if (v.isEmpty()) continue;
                if (col.isSelect() && !col.choices().contains(v)) {
                    throw new BusinessException(ErrorCode.ANSWER_VALUE_INVALID);
                }
                clean.put(col.key(), v);
            }
            if (!clean.isEmpty()) kept.add(clean);
        }
        if (kept.isEmpty()) return null;
        try {
            return JSON.writeValueAsString(kept);
        } catch (JsonProcessingException e) {
            throw new BusinessException(ErrorCode.ANSWER_VALUE_INVALID);
        }
    }

    /** 저장된 행 JSON → 행 목록 (PDF 출력용). 깨져 있으면 빈 목록 */
    public static List<Map<String, String>> parseRows(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return JSON.readValue(json, new TypeReference<List<Map<String, String>>>() {});
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }
}
