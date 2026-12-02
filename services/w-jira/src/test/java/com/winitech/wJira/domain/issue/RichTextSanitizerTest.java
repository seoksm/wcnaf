package com.winitech.wJira.domain.issue;

import com.winitech.common.exception.InvalidParamException;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 리치 텍스트 허용 목록(SCR-ISS-01 3번) - 스크립트·이벤트 속성·이미지 제거, 링크 rel 강제, 멘션 추출 */
class RichTextSanitizerTest {

    private final RichTextSanitizer sanitizer = new RichTextSanitizer();

    @Test
    void 서식은_남기고_스크립트와_이벤트_속성은_지운다() {
        String clean = sanitizer.sanitize("<p onclick=\"x()\"><strong>굵게</strong> <em>기울임</em> <u>밑줄</u> <s>취소</s>"
                + "<script>alert(1)</script></p><ul><li>항목</li></ul><pre><code class=\"language-java\">int a;</code></pre>", "설명");

        assertThat(clean).isEqualTo("<p><strong>굵게</strong> <em>기울임</em> <u>밑줄</u> <s>취소</s></p>"
                + "<ul><li>항목</li></ul><pre><code class=\"language-java\">int a;</code></pre>");
    }

    @Test
    void 이미지와_javascript_링크는_지우고_링크에는_rel을_붙인다() {
        String clean = sanitizer.sanitize("<p><img src=\"x\" onerror=\"alert(1)\"><a href=\"javascript:alert(1)\">나쁨</a>"
                + "<a href=\"https://example.com\" target=\"_blank\">좋음</a></p>", "설명");

        assertThat(clean).doesNotContain("img", "javascript", "target");
        assertThat(clean).contains("<a href=\"https://example.com\" rel=\"noopener noreferrer\">좋음</a>");
    }

    @Test
    void 내용이_없으면_null이다() {
        assertThat(sanitizer.sanitize(null, "설명")).isNull();
        assertThat(sanitizer.sanitize("   ", "설명")).isNull();
        assertThat(sanitizer.sanitize("<p><br></p><script>x</script>", "설명")).isNull();
        assertThat(sanitizer.sanitize("<table><tr><td></td></tr></table>", "설명")).contains("<table>");
    }

    @Test
    void 정제_후_64KB를_넘으면_거부한다() {
        String big = "<p>" + "가".repeat(RichTextSanitizer.MAX_BYTES / 3 + 10) + "</p>";

        assertThatThrownBy(() -> sanitizer.sanitize(big, "댓글"))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("댓글");
    }

    @Test
    void 멘션_링크에서_사용자_ID를_뽑고_잘못된_값은_건너뛴다() {
        UUID kim = UUID.randomUUID();
        String clean = sanitizer.sanitize("<p><a data-user-id=\"" + kim + "\" class=\"mention\">@김</a>"
                + "<a data-user-id=\"not-a-uuid\">@엉뚱</a><a data-user-id=\"" + kim + "\">@김</a></p>", "댓글");

        assertThat(sanitizer.mentionedUserIds(clean)).containsExactly(kim);
    }
}
