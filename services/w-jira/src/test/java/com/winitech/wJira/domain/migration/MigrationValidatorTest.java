package com.winitech.wJira.domain.migration;

import com.winitech.wJira.domain.projectMember.ProjectMember;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

/** ADM-02 사전 검증 - 필수값·형식·파일 안 중복·참조·투입 정보와 처리 방식별 계획 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MigrationValidatorTest {

    private static final UUID HONG = UUID.randomUUID();
    private static final UUID KIM = UUID.randomUUID();
    private static final UUID LEE = UUID.randomUUID();
    private static final UUID ERP_ID = UUID.randomUUID();

    @Mock private MigrationLookupReader lookupReader;

    private MigrationValidator validator;
    private final Map<String, List<MigrationInfo.UserRef>> users = new HashMap<>();
    private final Map<String, MigrationInfo.ProjectRef> projects = new HashMap<>();
    private final List<MigrationInfo.Membership> memberships = new ArrayList<>();

    @BeforeEach
    void setUp() {
        validator = new MigrationValidator(lookupReader);
        user("hong.gd", HONG, true);
        user("kim.cs", KIM, true);
        user("lee.yh", LEE, false);
        // 시스템에 이미 있는 프로젝트 ERP(리드 hong.gd, kim.cs는 뷰어)
        projects.put("ERP", MigrationInfo.ProjectRef.builder().projectId(ERP_ID).projectKey("ERP").name("전사 ERP").leadUserId(HONG).build());
        memberships.add(membership(ERP_ID, HONG, ProjectMember.Role.ADMIN));
        memberships.add(membership(ERP_ID, KIM, ProjectMember.Role.VIEWER));

        when(lookupReader.findUsersByUsernames(anyCollection())).thenReturn(users);
        when(lookupReader.findProjectsByKeys(anyCollection())).thenReturn(projects);
        when(lookupReader.findProjectsByNormalizedNames(anyCollection())).thenReturn(Map.of("전사 erp", projects.get("ERP")));
        when(lookupReader.findMemberships(anyCollection())).thenReturn(memberships);
    }

    // ───────────────────────── 프로젝트 ─────────────────────────

    @Test
    void 필수값_키_형식_사용자_템플릿_기간_오류를_행마다_모은다() {
        MigrationRow blank = project(2, "", "", "", "", "", "");
        MigrationRow badKey = project(3, "erp-2", "새 프로젝트", "nobody", "스크럼", "2026-12-31", "2026-01-01");
        MigrationRow disabledLead = project(4, "HR", "인사", "lee.yh", "", "2026-13-01", "");

        validator.validate(MigrationRun.Mode.UPSERT, List.of(blank, badKey, disabledLead), List.of());

        assertThat(reasons(blank)).containsExactly(
                "프로젝트 키: " + MigrationValidator.REQUIRED_MESSAGE,
                "이름: " + MigrationValidator.REQUIRED_MESSAGE,
                "리드(사용자 ID): " + MigrationValidator.REQUIRED_MESSAGE);
        assertThat(reasons(badKey)).containsExactly(
                "프로젝트 키: " + MigrationValidator.KEY_MESSAGE,
                "리드(사용자 ID): " + MigrationValidator.USER_NOT_FOUND_MESSAGE,
                "템플릿: " + MigrationValues.TEMPLATE_MESSAGE,
                "기간: " + MigrationValidator.PERIOD_ORDER_MESSAGE);
        assertThat(reasons(disabledLead)).containsExactly(
                "리드(사용자 ID): " + MigrationValidator.USER_DISABLED_MESSAGE,
                "시작일: " + MigrationValues.DATE_MESSAGE);
        assertThat(List.of(blank, badKey, disabledLead)).allMatch(row -> row.getPlanned() == MigrationRow.Action.ERROR);
    }

    @Test
    void 파일_안에서_키가_겹치면_뒤_행에_앞_행_번호를_알려준다() {
        MigrationRow first = project(2, "WMS", "물류", "hong.gd", "", "", "");
        MigrationRow second = project(5, "WMS", "물류 2", "hong.gd", "", "", "");

        validator.validate(MigrationRun.Mode.UPSERT, List.of(first, second), List.of());

        assertThat(first.getPlanned()).isEqualTo(MigrationRow.Action.CREATE);
        assertThat(reasons(second)).containsExactly("프로젝트 키: 파일 안에서 키가 중복됩니다(2행).");
    }

    @Test
    void 다른_프로젝트가_쓰는_이름이면_오류이고_같은_프로젝트를_갱신할_때는_괜찮다() {
        MigrationRow other = project(2, "NEW", " 전사 ERP ", "hong.gd", "", "", "");
        MigrationRow same = project(2, "ERP", "전사 ERP", "hong.gd", "", "", "");

        validator.validate(MigrationRun.Mode.UPSERT, List.of(other), List.of());
        assertThat(reasons(other)).containsExactly("이름: 다른 프로젝트(ERP)가 쓰는 이름입니다.");

        validator.validate(MigrationRun.Mode.UPSERT, List.of(same), List.of());
        assertThat(same.getPlanned()).isEqualTo(MigrationRow.Action.UPDATE);
    }

    @Test
    void 있는_키는_갱신_방식이면_갱신_신규만_방식이면_건너뛴다() {
        MigrationRow upsert = project(2, "ERP", "전사 ERP", "hong.gd", "버그 추적", "2026-01-02", "2026-12-31");
        MigrationRow insertOnly = project(2, "ERP", "전사 ERP", "hong.gd", "", "", "");

        validator.validate(MigrationRun.Mode.UPSERT, List.of(upsert), List.of());
        validator.validate(MigrationRun.Mode.INSERT_ONLY, List.of(insertOnly), List.of());

        assertThat(upsert.getPlanned()).isEqualTo(MigrationRow.Action.UPDATE);
        assertThat(insertOnly.getPlanned()).isEqualTo(MigrationRow.Action.SKIP);
    }

    @Test
    void 뷰어를_리드로_바꾸는_갱신은_오류다() {
        MigrationRow row = project(2, "ERP", "전사 ERP", "kim.cs", "", "", "");

        validator.validate(MigrationRun.Mode.UPSERT, List.of(row), List.of());

        assertThat(reasons(row)).containsExactly("리드(사용자 ID): " + MigrationValidator.VIEWER_LEAD_MESSAGE);
    }

    // ───────────────────────── 멤버 ─────────────────────────

    @Test
    void 멤버의_프로젝트는_시스템이나_같은_이관의_정상_프로젝트_행에_있어야_한다() {
        MigrationRow newProject = project(2, "WMS", "물류", "hong.gd", "", "", "");
        MigrationRow brokenProject = project(3, "CRM", "", "hong.gd", "", "", "");
        MigrationRow toNew = member(2, "WMS", "kim.cs", "멤버", "", "", "");
        MigrationRow toBroken = member(3, "CRM", "kim.cs", "멤버", "", "", "");
        MigrationRow toNowhere = member(4, "ERP2", "kim.cs", "멤버", "", "", "");

        validator.validate(MigrationRun.Mode.UPSERT, List.of(newProject, brokenProject), List.of(toNew, toBroken, toNowhere));

        assertThat(toNew.getPlanned()).isEqualTo(MigrationRow.Action.CREATE);
        assertThat(reasons(toBroken)).containsExactly("프로젝트 키: 프로젝트 파일 3행이 오류라 반영할 수 없습니다.");
        assertThat(reasons(toNowhere)).containsExactly("프로젝트 키: " + MigrationValidator.PROJECT_NOT_FOUND_MESSAGE);
    }

    @Test
    void 역할_투입률_투입_기간_규칙() {
        MigrationRow badRole = member(2, "ERP", "hong.gd", "팀장", "", "", "");
        MigrationRow overRate = member(3, "ERP", "kim.cs", "멤버", "2026-01-01", "2026-06-30", "120");
        MigrationRow reversed = member(4, "ERP", "new.one", "멤버", "2027-03-31", "2026-12-01", "50");
        MigrationRow rateOnly = member(5, "ERP", "hong.gd", "관리자", "", "", "50%");
        MigrationRow periodOnly = member(6, "ERP", "kim.cs", "뷰어", "2026-01-01", "2026-06-30", "");
        users.put("new.one", List.of(userRef("new.one", UUID.randomUUID(), true)));

        validator.validate(MigrationRun.Mode.UPSERT, List.of(), List.of(badRole, overRate, reversed, rateOnly, periodOnly));

        assertThat(reasons(badRole)).containsExactly("역할: " + MigrationValues.ROLE_MESSAGE);
        assertThat(reasons(overRate)).containsExactly("투입률(%): " + MigrationValues.RATE_MESSAGE);
        assertThat(reasons(reversed)).containsExactly("투입 기간: " + MigrationValidator.PERIOD_ORDER_MESSAGE);
        assertThat(reasons(rateOnly)).containsExactly(
                "투입률(%): " + MigrationValidator.ALLOCATION_PAIR_MESSAGE,
                "사용자 ID: 파일 안에서 같은 프로젝트·사용자가 중복됩니다(2행).");
        assertThat(reasons(periodOnly)).containsExactly(
                "투입률(%): " + MigrationValidator.ALLOCATION_PAIR_MESSAGE,
                "사용자 ID: 파일 안에서 같은 프로젝트·사용자가 중복됩니다(3행).");
    }

    @Test
    void 프로젝트_리드는_뷰어가_될_수_없다_파일에서_바뀌는_리드도_본다() {
        MigrationRow changeLead = project(2, "ERP", "전사 ERP", "hong.gd", "", "", "");
        MigrationRow newProject = project(3, "WMS", "물류", "kim.cs", "", "", "");
        MigrationRow leadAsViewer = member(2, "ERP", "HONG.GD", "뷰어", "", "", "");
        MigrationRow newLeadAsViewer = member(3, "WMS", "kim.cs", "viewer", "", "", "");

        validator.validate(MigrationRun.Mode.UPSERT, List.of(changeLead, newProject), List.of(leadAsViewer, newLeadAsViewer));

        assertThat(reasons(leadAsViewer)).containsExactly("역할: " + MigrationValidator.LEAD_VIEWER_MESSAGE);
        assertThat(reasons(newLeadAsViewer)).containsExactly("역할: " + MigrationValidator.LEAD_VIEWER_MESSAGE);
    }

    @Test
    void 이미_멤버면_갱신_또는_건너뜀이고_새_프로젝트의_멤버는_등록이다() {
        MigrationRow newProject = project(2, "WMS", "물류", "hong.gd", "", "", "");
        MigrationRow existing = member(2, "ERP", "kim.cs", "멤버", "2026-01-01", "2026-06-30", "50");
        MigrationRow leadOfNew = member(3, "WMS", "hong.gd", "관리자", "", "", "");

        validator.validate(MigrationRun.Mode.UPSERT, List.of(newProject), List.of(existing, leadOfNew));
        assertThat(existing.getPlanned()).isEqualTo(MigrationRow.Action.UPDATE);
        assertThat(leadOfNew.getPlanned()).isEqualTo(MigrationRow.Action.CREATE);

        MigrationRow again = member(2, "ERP", "kim.cs", "멤버", "", "", "");
        validator.validate(MigrationRun.Mode.INSERT_ONLY, List.of(), List.of(again));
        assertThat(again.getPlanned()).isEqualTo(MigrationRow.Action.SKIP);
    }

    // ───────────────────────── 도우미 ─────────────────────────

    private void user(String username, UUID id, boolean enabled) {
        users.put(username, List.of(userRef(username, id, enabled)));
    }

    private static MigrationInfo.UserRef userRef(String username, UUID id, boolean enabled) {
        return MigrationInfo.UserRef.builder().userId(id).username(username).name(username).enabled(enabled).build();
    }

    private static MigrationInfo.Membership membership(UUID projectId, UUID userId, ProjectMember.Role role) {
        return MigrationInfo.Membership.builder().key(new MigrationInfo.MemberKey(projectId, userId)).role(role).build();
    }

    private static MigrationRow project(int rowNo, String key, String name, String lead, String template, String start, String end) {
        Map<MigrationField, String> values = new EnumMap<>(MigrationField.class);
        values.put(MigrationField.PROJECT_KEY, key);
        values.put(MigrationField.PROJECT_NAME, name);
        values.put(MigrationField.LEAD, lead);
        values.put(MigrationField.TEMPLATE, template);
        values.put(MigrationField.START_DATE, start);
        values.put(MigrationField.END_DATE, end);
        return new MigrationRow(MigrationSheet.PROJECT, rowNo, values);
    }

    private static MigrationRow member(int rowNo, String key, String userId, String role, String start, String end, String rate) {
        Map<MigrationField, String> values = new EnumMap<>(MigrationField.class);
        values.put(MigrationField.MEMBER_PROJECT_KEY, key);
        values.put(MigrationField.USER_ID, userId);
        values.put(MigrationField.ROLE, role);
        values.put(MigrationField.ALLOCATION_START, start);
        values.put(MigrationField.ALLOCATION_END, end);
        values.put(MigrationField.ALLOCATION_RATE, rate);
        return new MigrationRow(MigrationSheet.MEMBER, rowNo, values);
    }

    private static List<String> reasons(MigrationRow row) {
        return row.getErrors().stream().map(error -> error.getField() + ": " + error.getReason()).toList();
    }
}
