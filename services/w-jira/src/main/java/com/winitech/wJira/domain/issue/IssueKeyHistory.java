package com.winitech.wJira.domain.issue;

import com.winitech.common.domain.AbstractEntity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import java.util.UUID;

/** 이동 전 키(ISS-06) - 이전 키로 들어오면 새 키 이슈로 넘긴다. 키는 다시 쓰지 않아 겹치지 않는다 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IssueKeyHistory extends AbstractEntity {

    @Id
    @Column(name = "old_key")
    private String oldKey;

    private UUID issueId;

    private UUID movedBy;

    public IssueKeyHistory(@NonNull String oldKey, @NonNull UUID issueId, UUID movedBy) {
        this.oldKey = oldKey;
        this.issueId = issueId;
        this.movedBy = movedBy;
    }
}
