package com.ctms.common;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.safety.Safelist;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 서식 있는 서술형 답변 · Additional Comments (화면의 Tiptap 편집기가 만든 HTML).
 *
 * <p>허용: 굵게 · 기울임 · 밑줄 · 글머리 목록 · 번호 목록 · 글자 색 · 형광펜.
 * 색은 화면 팔레트와 같은 값만 — 프론트 lib/richText.ts 와 맞출 것.
 *
 * <p>예전 답변(일반 텍스트)도 그대로 섞여 있음 — {@link #isRich} 로 구분해 일반 텍스트는 escape 해서 보여줌.
 * HTML 은 저장할 때 걸러내고, PDF 에 실을 때 한 번 더 거름 (이 클래스가 생기기 전에 들어간 값 대비).
 */
public final class RichText {

    private RichText() {}

    /** 글자 색 — 빨강 · 파랑 · 초록 · 주황 */
    public static final Set<String> TEXT_COLORS = Set.of("#dc2626", "#2563eb", "#16a34a", "#ea580c");
    /** 형광펜 — 노랑 · 초록 · 파랑 · 분홍 */
    public static final Set<String> HIGHLIGHT_COLORS = Set.of("#fef4a6", "#cbf9db", "#cde2fe", "#fbdbed");

    /** 편집기가 만든 HTML 은 항상 문단이나 목록으로 시작함 */
    private static final Pattern RICH = Pattern.compile("^\\s*<(p|ul|ol)[\\s>]", Pattern.CASE_INSENSITIVE);
    private static final Pattern HEX = Pattern.compile("#[0-9a-fA-F]{6}");
    private static final Pattern RGB = Pattern.compile("rgb\\(\\s*(\\d{1,3})\\s*,\\s*(\\d{1,3})\\s*,\\s*(\\d{1,3})\\s*\\)");

    private static final Safelist SAFELIST = Safelist.none()
            .addTags("p", "br", "strong", "em", "u", "ul", "ol", "li", "span", "mark")
            .addAttributes("span", "style")
            .addAttributes("mark", "style", "data-color")
            .addAttributes("ol", "start");

    private static final Document.OutputSettings OUTPUT = new Document.OutputSettings().prettyPrint(false);

    public static boolean isRich(String value) {
        return value != null && RICH.matcher(value).find();
    }

    /**
     * 저장 전 정제. 일반 텍스트는 그대로, HTML 은 허용한 태그·색만 남김.
     * 글자가 하나도 없으면 null — 빈 문단만 남은 답변을 필수 검사에서 빈 칸으로 잡도록
     */
    public static String sanitize(String value) {
        if (value == null || value.isBlank()) return null;
        if (!isRich(value)) return value.trim();
        Document doc = Jsoup.parseBodyFragment(Jsoup.clean(value, "", SAFELIST, OUTPUT));
        doc.outputSettings(OUTPUT);
        if (doc.body().text().isBlank()) return null;

        for (Element span : doc.body().select("span")) {
            String color = normalize(styleValue(span.attr("style"), "color"));
            if (color != null && TEXT_COLORS.contains(color)) {
                span.clearAttributes().attr("style", "color: " + color);
            } else {
                span.unwrap();
            }
        }
        for (Element mark : doc.body().select("mark")) {
            String color = normalize(mark.hasAttr("data-color")
                    ? mark.attr("data-color") : styleValue(mark.attr("style"), "background-color"));
            if (color != null && HIGHLIGHT_COLORS.contains(color)) {
                mark.clearAttributes().attr("data-color", color)
                        .attr("style", "background-color: " + color + "; color: inherit");
            } else {
                mark.unwrap();
            }
        }
        for (Element ol : doc.body().select("ol[start]")) {
            if (!ol.attr("start").matches("\\d{1,4}")) ol.removeAttr("start");
        }
        return doc.body().html().trim();
    }

    /** PDF 등 HTML 에 그대로 넣을 모양 — 일반 텍스트는 escape 후 줄바꿈만 살림 */
    public static String toHtml(String value) {
        if (value == null || value.isBlank()) return "";
        if (isRich(value)) {
            String clean = sanitize(value);
            return clean != null ? clean : "";
        }
        return escape(value).replace("\n", "<br/>");
    }

    /** style 속성에서 한 항목의 값 */
    private static String styleValue(String style, String property) {
        if (style == null) return null;
        for (String decl : style.split(";")) {
            int colon = decl.indexOf(':');
            if (colon < 0) continue;
            if (decl.substring(0, colon).trim().equalsIgnoreCase(property)) {
                return decl.substring(colon + 1).trim();
            }
        }
        return null;
    }

    /** #RRGGBB 소문자로 — 브라우저가 rgb(…) 로 바꿔 보내는 경우가 있음 */
    private static String normalize(String color) {
        if (color == null) return null;
        String c = color.trim().toLowerCase(Locale.ROOT);
        if (HEX.matcher(c).matches()) return c;
        Matcher m = RGB.matcher(c);
        if (m.matches()) {
            int r = Integer.parseInt(m.group(1)), g = Integer.parseInt(m.group(2)), b = Integer.parseInt(m.group(3));
            if (r > 255 || g > 255 || b > 255) return null;
            return String.format("#%02x%02x%02x", r, g, b);
        }
        return null;
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
