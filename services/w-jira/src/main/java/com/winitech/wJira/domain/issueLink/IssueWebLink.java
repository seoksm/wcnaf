package com.winitech.wJira.domain.issueLink;

import com.winitech.common.domain.AbstractEntity;
import com.winitech.common.exception.InvalidParamException;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import java.net.URI;
import java.util.UUID;

/** 웹 링크(URL·제목, SCR-ISS-03). 링크 유형과 별개다. http·https만 받는다 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IssueWebLink extends AbstractEntity {

    public static final int URL_MAX = 2000;
    public static final int TITLE_MAX = 200;

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "com.winitech.common.library.core.JpaUUIDv7Generator")
    @Column(name = "web_link_id")
    private UUID id;

    private UUID createdBy;

    private UUID issueId;

    private String url;

    private String title;

    @Builder
    public IssueWebLink(@NonNull UUID issueId, String url, String title, @NonNull UUID createdBy) {
        this.issueId = issueId;
        this.url = validateUrl(url);
        String trimmedTitle = title == null ? "" : title.trim();
        if (trimmedTitle.length() > TITLE_MAX) {
            throw new InvalidParamException("링크 제목은 " + TITLE_MAX + "자까지 입력할 수 있습니다.");
        }
        this.title = trimmedTitle.isEmpty() ? null : trimmedTitle;
        this.createdBy = createdBy;
    }

    /** 화면에 보일 이름 - 제목이 없으면 URL */
    public String displayName() {
        return title == null ? url : title;
    }

    private static String validateUrl(String url) {
        String trimmed = url == null ? "" : url.trim();
        if (trimmed.isEmpty() || trimmed.length() > URL_MAX) {
            throw new InvalidParamException("URL은 1~" + URL_MAX + "자로 입력하세요.");
        }
        try {
            URI uri = URI.create(trimmed);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
            if (!(scheme.equals("http") || scheme.equals("https")) || uri.getHost() == null) {
                throw new InvalidParamException("http:// 또는 https://로 시작하는 주소를 입력하세요.");
            }
        } catch (IllegalArgumentException e) {
            throw new InvalidParamException("올바른 주소가 아닙니다(" + trimmed + ").");
        }
        return trimmed;
    }
}
