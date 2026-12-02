package com.winitech.wJira.infrastructure.projectMember;

import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.projectMember.ProjectMemberInfo;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** 멤버 이력 스냅샷(ProjectMember.snapshot() JSON) 읽기 - 화면 C 변경 이력 */
class MemberSnapshotParserTest {

    @Test
    void 역할과_투입_정보를_읽는다() {
        ProjectMember member = ProjectMember.builder().projectId(java.util.UUID.randomUUID()).userId(java.util.UUID.randomUUID())
                .role(ProjectMember.Role.MEMBER).createdBy(java.util.UUID.randomUUID())
                .startDate(LocalDate.of(2026, 12, 14)).endDate(LocalDate.of(2027, 3, 31)).allocationRate(30).build();

        ProjectMemberInfo.Snapshot snapshot = MemberSnapshotParser.parse(member.snapshot());

        assertThat(snapshot.getRole()).isEqualTo(ProjectMember.Role.MEMBER);
        assertThat(snapshot.getStartDate()).isEqualTo(LocalDate.of(2026, 12, 14));
        assertThat(snapshot.getEndDate()).isEqualTo(LocalDate.of(2027, 3, 31));
        assertThat(snapshot.getAllocationRate()).isEqualTo(30);
    }

    @Test
    void 투입_정보가_없으면_역할만_채운다() {
        ProjectMemberInfo.Snapshot snapshot = MemberSnapshotParser.parse("{\"role\":\"ADMIN\"}");

        assertThat(snapshot.getRole()).isEqualTo(ProjectMember.Role.ADMIN);
        assertThat(snapshot.getStartDate()).isNull();
        assertThat(snapshot.getAllocationRate()).isNull();
    }

    @Test
    void 비었거나_형식이_틀리면_화면을_막지_않고_비운다() {
        assertThat(MemberSnapshotParser.parse(null)).isNull();
        assertThat(MemberSnapshotParser.parse("")).isNull();
        assertThat(MemberSnapshotParser.parse("{role:")).isNull();
        assertThat(MemberSnapshotParser.parse("{\"role\":\"OWNER\",\"startDate\":\"2026-13-01\"}"))
                .satisfies(snapshot -> {
                    assertThat(snapshot.getRole()).isNull();
                    assertThat(snapshot.getStartDate()).isNull();
                });
    }
}
