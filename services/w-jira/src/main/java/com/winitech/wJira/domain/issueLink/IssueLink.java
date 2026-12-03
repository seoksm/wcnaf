package com.winitech.wJira.domain.issueLink;

import com.winitech.common.domain.AbstractEntity;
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
import java.util.UUID;

/** 두 이슈 사이 링크(SCR-ISS-03 연결된 이슈). source에서 바깥쪽 문구, target에서 안쪽 문구로 보인다 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IssueLink extends AbstractEntity {

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "com.winitech.common.library.core.JpaUUIDv7Generator")
    @Column(name = "link_id")
    private UUID id;

    private UUID createdBy;

    private UUID sourceIssueId;

    private UUID targetIssueId;

    private UUID linkTypeId;

    @Builder
    public IssueLink(@NonNull UUID sourceIssueId, @NonNull UUID targetIssueId, @NonNull UUID linkTypeId, @NonNull UUID createdBy) {
        this.sourceIssueId = sourceIssueId;
        this.targetIssueId = targetIssueId;
        this.linkTypeId = linkTypeId;
        this.createdBy = createdBy;
    }

    public boolean involves(UUID issueId) {
        return sourceIssueId.equals(issueId) || targetIssueId.equals(issueId);
    }
}
