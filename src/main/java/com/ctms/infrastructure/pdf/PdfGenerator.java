package com.ctms.infrastructure.pdf;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.Margin;
import com.microsoft.playwright.options.WaitUntilState;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class PdfGenerator {

    private Playwright playwright;
    private Browser browser;

    @PostConstruct
    public void init() {
        playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true));
        log.info("Playwright browser initialized");
    }

    @PreDestroy
    public void destroy() {
        if (browser != null) browser.close();
        if (playwright != null) playwright.close();
        log.info("Playwright browser closed");
    }

    public byte[] generateFromHtml(String html) {
        return generateFromHtml(html, null, null);
    }

    /**
     * 매 페이지에 반복되는 머리말/꼬리말
     */
    public byte[] generateFromHtml(String html, String headerHtml, String footerHtml) {
        boolean withHeaderFooter = headerHtml != null || footerHtml != null;
        try (BrowserContext context = browser.newContext();
             Page page = context.newPage()) {
            page.setContent(html, new Page.SetContentOptions()
                    .setWaitUntil(WaitUntilState.NETWORKIDLE));

            Page.PdfOptions options = new Page.PdfOptions()
                    .setFormat("A4")
                    .setPrintBackground(true)
                    .setMargin(new Margin()
                            // 머리말/꼬리말이 본문과 겹치지 않도록 위아래 여백을 추가
                            .setTop(withHeaderFooter ? "33mm" : "20mm")
                            .setBottom(withHeaderFooter ? "25mm" : "20mm")
                            .setLeft("15mm").setRight("15mm"));

            if (withHeaderFooter) {
                options.setDisplayHeaderFooter(true)
                        .setHeaderTemplate(headerHtml != null ? headerHtml : "<span></span>")
                        .setFooterTemplate(footerHtml != null ? footerHtml : "<span></span>");
            }
            return page.pdf(options);
        }
    }
}
