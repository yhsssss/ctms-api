package com.ctms.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RichTextTest {

    @Test
    void plainTextIsKeptAndEscapedForPdf() {
        assertThat(RichText.isRich("line 1\nline 2")).isFalse();
        assertThat(RichText.sanitize("  a < b  ")).isEqualTo("a < b");
        assertThat(RichText.toHtml("a < b\n<script>x</script>"))
                .isEqualTo("a &lt; b<br/>&lt;script&gt;x&lt;/script&gt;");
    }

    @Test
    void keepsAllowedFormatting() {
        String html = "<p><strong>B</strong> <em>I</em> <u>U</u></p><ul><li><p>one</p></li></ul>"
                + "<ol><li><p>two</p></li></ol>";
        assertThat(RichText.sanitize(html)).isEqualTo(html);
    }

    @Test
    void keepsPaletteColorsAndNormalizesRgb() {
        assertThat(RichText.sanitize("<p><span style=\"color: rgb(220, 38, 38)\">red</span></p>"))
                .isEqualTo("<p><span style=\"color: #dc2626\">red</span></p>");
        assertThat(RichText.sanitize("<p><mark data-color=\"#FEF4A6\" style=\"background-color: #fef4a6; color: inherit\">hi</mark></p>"))
                .isEqualTo("<p><mark data-color=\"#fef4a6\" style=\"background-color: #fef4a6; color: inherit\">hi</mark></p>");
    }

    @Test
    void dropsColorsOutsidePaletteButKeepsText() {
        assertThat(RichText.sanitize("<p><span style=\"color: #123456; position: fixed\">x</span></p>"))
                .isEqualTo("<p>x</p>");
        assertThat(RichText.sanitize("<p><mark style=\"background-color: url(evil)\">y</mark></p>"))
                .isEqualTo("<p>y</p>");
    }

    @Test
    void stripsScriptsAndUnknownTagsAndAttributes() {
        String out = RichText.sanitize("<p onclick=\"x()\">a<script>alert(1)</script><img src=x onerror=y>"
                + "<a href=\"javascript:z\">link</a></p>");
        assertThat(out).isEqualTo("<p>alink</p>");
    }

    @Test
    void emptyParagraphsCountAsEmpty() {
        assertThat(RichText.sanitize("<p></p>")).isNull();
        assertThat(RichText.sanitize("<ul><li><p> </p></li></ul>")).isNull();
    }
}
