package com.winitech.wJira.domain.issue;

import com.winitech.common.domain.AbstractEntity;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import java.util.UUID;

/**
 * 이슈 이력 - 추가만 한다. createAt이 변경 시각.
 * 표시값(beforeDisplay·afterDisplay)을 함께 저장해 상태 이름이나 코드명이 바뀌어도 당시 값이 보이게 한다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IssueHistory extends AbstractEntity {

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "com.winitech.common.library.core.JpaUUIDv7Generator")
    @Column(name = "history_id")
    private UUID id;

    @NonNull
    private UUID issueId;

    /** null = 시스템 */
    private UUID actorId;

    @NonNull
    @Enumerated(EnumType.STRING)
    private Type changeType;

    private String field;

    private String beforeValue;

    private String afterValue;

    private String beforeDisplay;

    private String afterDisplay;

    private String transitionName;

    public enum Type {
        CREATE, FIELD, TRANSITION, WORKFLOW_CHANGE, COMMENT_DELETE, DELETE
    }

    @Builder
    public IssueHistory(@NonNull UUID issueId, UUID actorId, @NonNull Type changeType, String field,
                        String beforeValue, String afterValue, String beforeDisplay, String afterDisplay,
                        String transitionName) {
        this.issueId = issueId;
        this.actorId = actorId;
        this.changeType = changeType;
        this.field = field;
        this.beforeValue = beforeValue;
        this.afterValue = afterValue;
        this.beforeDisplay = beforeDisplay;
        this.afterDisplay = afterDisplay;
        this.transitionName = transitionName;
    }
}
