package com.winitech.wJira.domain.issueLink;

import com.winitech.common.domain.AbstractEntity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import java.util.UUID;

/**
 * 이슈 링크 유형(SCR-ADM-07 화면 A). 바깥쪽 문구는 링크를 건 이슈에서, 안쪽 문구는 상대 이슈에서 보인다.
 * 관리 화면이 아직 없어 V7이 넣은 기본 유형(차단·관련·중복·복제)을 읽기만 한다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IssueLinkType extends AbstractEntity {

    @Id
    @Column(name = "link_type_id")
    private UUID id;

    private String name;

    private String outward;

    private String inward;

    private int sortSeq;

    /** CLONE(복제)·BLOCK(차단) - 시스템이 쓰는 유형 */
    private String systemType;
}
