package com.winitech.wJira.domain.issue;

import com.winitech.common.exception.InvalidParamException;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 이슈 설명·댓글(리치 텍스트) 허용 목록 정제 - XSS 방지(SCR-ISS-01 3번, ISS-03 처리 규칙).
 * 굵게·기울임·밑줄·목록·링크·코드·표만 남긴다. @멘션은 MVP에서 본문 링크(a[data-user-id])로 저장한다.
 */
@Component
public class RichTextSanitizer {

    public static final int MAX_BYTES = 64 * 1024;

    private static final Safelist SAFELIST = Safelist.relaxed()
            .removeTags("img")
            .addTags("span", "s", "hr")
            .addAttributes("a", "data-user-id", "class")
            .addAttributes("span", "class")
            .addAttributes("code", "class")
            .addAttributes("pre", "class")
            .addProtocols("a", "href", "http", "https", "mailto")
            .addEnforcedAttribute("a", "rel", "noopener noreferrer");

    /** null·빈 본문은 null. 정제 후 64KB를 넘으면 거부한다 */
    public String sanitize(String html, String fieldName) {
        if (html == null || html.isBlank()) {
            return null;
        }
        String clean = Jsoup.clean(html, "", SAFELIST, new Document.OutputSettings().prettyPrint(false));
        if (Jsoup.parse(clean).text().isBlank() && !clean.contains("<table") && !clean.contains("<hr")) {
            return null;
        }
        if (clean.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new InvalidParamException(fieldName + "이(가) 너무 깁니다(최대 64KB).");
        }
        return clean;
    }

    /** 정제된 본문에서 멘션 대상 사용자 ID(a[data-user-id]) */
    public Set<UUID> mentionedUserIds(String cleanHtml) {
        Set<UUID> result = new LinkedHashSet<>();
        if (cleanHtml == null) {
            return result;
        }
        for (Element link : Jsoup.parseBodyFragment(cleanHtml).select("a[data-user-id]")) {
            try {
                result.add(UUID.fromString(link.attr("data-user-id")));
            } catch (IllegalArgumentException ignored) {
                // 잘못된 값은 멘션으로 보지 않는다
            }
        }
        return result;
    }
}
