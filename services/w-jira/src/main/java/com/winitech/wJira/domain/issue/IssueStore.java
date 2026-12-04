package com.winitech.wJira.domain.issue;

import java.util.List;
import java.util.UUID;

public interface IssueStore {

    Issue store(Issue issue);

    IssueComment storeComment(IssueComment comment);

    IssueHistory storeHistory(IssueHistory history);

    /** 버전·수정 시각을 응답에 담기 위해 바로 반영한다 */
    void flush();

    /** 프로젝트별 이슈 번호 발급(INSERT ... ON CONFLICT ... RETURNING, smart-asset V6 방식). 삭제된 번호도 다시 쓰지 않는다 */
    int nextIssueNumber(UUID projectId);

    /** 새 이슈 순위 - 프로젝트 맨 뒤(가장 큰 순위 + 간격). 새 이슈는 자기 섹션 맨 아래에 들어간다(AGL-03 11번) */
    long nextRank(UUID projectId);

    /** 댓글을 달면 이슈 수정 시각을 갱신한다(버전은 올리지 않아 다른 사람의 필드 편집과 충돌하지 않게) */
    void touch(UUID issueId);

    /** 이동 전 키(ISS-06) */
    void storeKeyHistory(IssueKeyHistory history);

    /** 레이블을 통째로 바꾼다(지정 순서) */
    void replaceLabels(UUID issueId, List<String> labels);

    /** 구성요소를 통째로 바꾼다(지정 순서) */
    void replaceComponents(UUID issueId, List<UUID> componentIds);

    /** 열람 기록 - 사용자·이슈별 최신 1건(내 이슈 "최근 본 이슈") */
    void recordView(UUID userId, UUID issueId);
}
