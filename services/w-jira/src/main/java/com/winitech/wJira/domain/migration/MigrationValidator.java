package com.winitech.wJira.domain.migration;

import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 사전 검증(SCR-ADM-02 6·7번). DB에는 아무것도 쓰지 않고, 행마다 계획(등록·갱신·건너뜀)과 오류를 붙인다.
 * 규칙: 필수값, 키 형식, 파일 안 중복, 참조(사용자 사본·프로젝트), 투입률 1~100, 기간 시작 ≤ 종료.
 * 실행할 때 데이터가 바뀌었을 수 있으므로 MigrationApplier가 같은 규칙을 다시 본다.
 */
@Component
@RequiredArgsConstructor
public class MigrationValidator {

    static final String REQUIRED_MESSAGE = "필수 항목입니다.";
    static final String KEY_MESSAGE = "영문 대문자로 시작하는 대문자·숫자 2~10자여야 합니다.";
    static final String USER_NOT_FOUND_MESSAGE = "사용자 사본에 없는 사용자입니다.";
    static final String USER_DISABLED_MESSAGE = "사용 중지된 사용자입니다.";
    static final String USER_AMBIGUOUS_MESSAGE = "대소문자만 다른 사용자 ID가 여럿이라 정할 수 없습니다.";
    static final String PERIOD_PAIR_MESSAGE = "시작일과 종료일을 함께 입력하거나 둘 다 비우세요.";
    static final String PERIOD_ORDER_MESSAGE = "시작일이 종료일보다 늦습니다.";
    static final String ALLOCATION_PAIR_MESSAGE = "투입 기간과 투입률은 함께 입력하거나 모두 비우세요.";
    static final String LEAD_VIEWER_MESSAGE = "프로젝트 리드는 뷰어가 될 수 없습니다.";
    static final String VIEWER_LEAD_MESSAGE = "뷰어는 리드가 될 수 없습니다. 멤버·투입인력에서 역할을 먼저 바꾸세요.";
    static final String PROJECT_NOT_FOUND_MESSAGE = "파일과 시스템 어디에도 없는 프로젝트입니다.";

    private final MigrationLookupReader lookupReader;

    public void validate(MigrationRun.Mode mode, List<MigrationRow> projectRows, List<MigrationRow> memberRows) {
        Context context = loadContext(projectRows, memberRows);
        projectRows.forEach(row -> validateProject(mode, row, context));
        memberRows.forEach(row -> validateMember(mode, row, context));
    }

    // ───────────────────────── 기존 데이터 ─────────────────────────

    private Context loadContext(List<MigrationRow> projectRows, List<MigrationRow> memberRows) {
        Set<String> usernames = Stream.concat(
                        projectRows.stream().map(row -> row.value(MigrationField.LEAD)),
                        memberRows.stream().map(row -> row.value(MigrationField.USER_ID)))
                .map(MigrationValues::normalizeUsername)
                .filter(name -> !name.isEmpty())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Set<String> keys = Stream.concat(
                        projectRows.stream().map(row -> row.value(MigrationField.PROJECT_KEY)),
                        memberRows.stream().map(row -> row.value(MigrationField.MEMBER_PROJECT_KEY)))
                .filter(key -> !key.isEmpty())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Set<String> names = projectRows.stream()
                .map(row -> MigrationValues.normalizeName(row.value(MigrationField.PROJECT_NAME)))
                .filter(name -> !name.isEmpty())
                .collect(Collectors.toCollection(LinkedHashSet::new));

        Context context = new Context();
        context.users = usernames.isEmpty() ? Map.of() : lookupReader.findUsersByUsernames(usernames);
        context.projects = keys.isEmpty() ? Map.of() : lookupReader.findProjectsByKeys(keys);
        context.projectsByName = names.isEmpty() ? Map.of() : lookupReader.findProjectsByNormalizedNames(names);
        Set<UUID> projectIds = context.projects.values().stream()
                .map(MigrationInfo.ProjectRef::getProjectId)
                .collect(Collectors.toSet());
        context.memberships = projectIds.isEmpty() ? Map.of() : lookupReader.findMemberships(projectIds).stream()
                .collect(Collectors.toMap(MigrationInfo.Membership::getKey, MigrationInfo.Membership::getRole, (a, b) -> a));
        return context;
    }

    /** 검증 중에 모으는 값 */
    private static class Context {
        Map<String, List<MigrationInfo.UserRef>> users;
        Map<String, MigrationInfo.ProjectRef> projects;
        Map<String, MigrationInfo.ProjectRef> projectsByName;
        Map<MigrationInfo.MemberKey, ProjectMember.Role> memberships;
        /** 파일 안에서 처음 나온 키·이름의 행(중복 행 번호 안내용) */
        final Map<String, MigrationRow> projectRowByKey = new HashMap<>();
        final Map<String, MigrationRow> projectRowByName = new HashMap<>();
        final Map<String, MigrationRow> memberRowByKey = new HashMap<>();
        /** 이 이관이 끝난 뒤의 프로젝트 리드(파일 행이 반영될 때 바뀌는 리드 포함) */
        final Map<String, UUID> leadByKey = new HashMap<>();
    }

    // ───────────────────────── 프로젝트 ─────────────────────────

    private void validateProject(MigrationRun.Mode mode, MigrationRow row, Context context) {
        requireValues(row, MigrationField.PROJECT_KEY, MigrationField.PROJECT_NAME, MigrationField.LEAD);

        String key = row.value(MigrationField.PROJECT_KEY);
        if (!key.isEmpty()) {
            if (!Project.KEY_PATTERN.matcher(key).matches()) {
                row.addError(MigrationField.PROJECT_KEY, key, KEY_MESSAGE);
            } else {
                MigrationRow first = context.projectRowByKey.putIfAbsent(key, row);
                if (first != null) {
                    row.addError(MigrationField.PROJECT_KEY, key, "파일 안에서 키가 중복됩니다(" + first.getRowNo() + "행).");
                }
            }
        }
        MigrationInfo.ProjectRef existing = key.isEmpty() ? null : context.projects.get(key);

        String name = row.value(MigrationField.PROJECT_NAME);
        if (!name.isEmpty()) {
            if (name.length() < Project.NAME_MIN || name.length() > Project.NAME_MAX) {
                row.addError(MigrationField.PROJECT_NAME, name, Project.NAME_MIN + "~" + Project.NAME_MAX + "자여야 합니다.");
            } else {
                String normalized = MigrationValues.normalizeName(name);
                MigrationRow first = context.projectRowByName.putIfAbsent(normalized, row);
                MigrationInfo.ProjectRef sameName = context.projectsByName.get(normalized);
                if (first != null) {
                    row.addError(MigrationField.PROJECT_NAME, name, "파일 안에서 이름이 중복됩니다(" + first.getRowNo() + "행).");
                } else if (sameName != null && (existing == null || !sameName.getProjectId().equals(existing.getProjectId()))) {
                    row.addError(MigrationField.PROJECT_NAME, name, "다른 프로젝트(" + sameName.getProjectKey() + ")가 쓰는 이름입니다.");
                }
            }
        }

        MigrationInfo.UserRef lead = resolveUser(row, MigrationField.LEAD, context);
        parse(row, MigrationField.TEMPLATE, () -> MigrationValues.template(row.value(MigrationField.TEMPLATE)));
        checkPeriod(row, MigrationField.START_DATE, MigrationField.END_DATE, "기간");
        String description = row.value(MigrationField.DESCRIPTION);
        if (description.length() > Project.DESCRIPTION_MAX) {
            row.addError(MigrationField.DESCRIPTION, description.substring(0, 30) + "…",
                    String.format("%,d", Project.DESCRIPTION_MAX) + "자 이내여야 합니다.");
        }

        MigrationRow.Action action;
        if (existing == null) {
            action = MigrationRow.Action.CREATE;
        } else if (mode == MigrationRun.Mode.INSERT_ONLY) {
            action = MigrationRow.Action.SKIP;
        } else {
            action = MigrationRow.Action.UPDATE;
            if (lead != null && !lead.getUserId().equals(existing.getLeadUserId())
                    && context.memberships.get(new MigrationInfo.MemberKey(existing.getProjectId(), lead.getUserId()))
                    == ProjectMember.Role.VIEWER) {
                row.addError(MigrationField.LEAD, row.value(MigrationField.LEAD), VIEWER_LEAD_MESSAGE);
            }
        }
        row.plan(action);

        if (!key.isEmpty() && context.projectRowByKey.get(key) == row) {
            boolean leadChanges = lead != null && (action == MigrationRow.Action.CREATE || action == MigrationRow.Action.UPDATE)
                    && row.getPlanned() != MigrationRow.Action.ERROR;
            UUID effectiveLead = leadChanges ? lead.getUserId() : existing == null ? null : existing.getLeadUserId();
            if (effectiveLead != null) {
                context.leadByKey.put(key, effectiveLead);
            }
        }
    }

    // ───────────────────────── 멤버 ─────────────────────────

    private void validateMember(MigrationRun.Mode mode, MigrationRow row, Context context) {
        requireValues(row, MigrationField.MEMBER_PROJECT_KEY, MigrationField.USER_ID, MigrationField.ROLE);

        String key = row.value(MigrationField.MEMBER_PROJECT_KEY);
        MigrationInfo.ProjectRef existing = key.isEmpty() ? null : context.projects.get(key);
        boolean createdInRun = false;
        if (!key.isEmpty() && existing == null) {
            MigrationRow projectRow = context.projectRowByKey.get(key);
            if (projectRow == null) {
                row.addError(MigrationField.MEMBER_PROJECT_KEY, key, PROJECT_NOT_FOUND_MESSAGE);
            } else if (projectRow.getPlanned() == MigrationRow.Action.ERROR) {
                row.addError(MigrationField.MEMBER_PROJECT_KEY, key,
                        "프로젝트 파일 " + projectRow.getRowNo() + "행이 오류라 반영할 수 없습니다.");
            } else {
                createdInRun = true;
            }
        }

        MigrationInfo.UserRef user = resolveUser(row, MigrationField.USER_ID, context);
        ProjectMember.Role role = row.isBlank(MigrationField.ROLE) ? null
                : parse(row, MigrationField.ROLE, () -> MigrationValues.role(row.value(MigrationField.ROLE)));
        boolean ratePresent = !row.isBlank(MigrationField.ALLOCATION_RATE);
        Integer rate = parse(row, MigrationField.ALLOCATION_RATE, () -> MigrationValues.rate(row.value(MigrationField.ALLOCATION_RATE)));
        checkPeriod(row, MigrationField.ALLOCATION_START, MigrationField.ALLOCATION_END, "투입 기간");
        if (ratePresent && rate != null && row.isBlank(MigrationField.ALLOCATION_START) && row.isBlank(MigrationField.ALLOCATION_END)) {
            row.addError(MigrationField.ALLOCATION_RATE, row.value(MigrationField.ALLOCATION_RATE), ALLOCATION_PAIR_MESSAGE);
        }

        if (!key.isEmpty() && !row.isBlank(MigrationField.USER_ID)) {
            String memberKey = key + "\n" + MigrationValues.normalizeUsername(row.value(MigrationField.USER_ID));
            MigrationRow first = context.memberRowByKey.putIfAbsent(memberKey, row);
            if (first != null) {
                row.addError(MigrationField.USER_ID, row.value(MigrationField.USER_ID),
                        "파일 안에서 같은 프로젝트·사용자가 중복됩니다(" + first.getRowNo() + "행).");
            }
        }
        if (user != null && role == ProjectMember.Role.VIEWER && user.getUserId().equals(context.leadByKey.get(key))) {
            row.addError(MigrationField.ROLE, row.value(MigrationField.ROLE), LEAD_VIEWER_MESSAGE);
        }

        MigrationRow.Action action = MigrationRow.Action.CREATE;
        if (!createdInRun && existing != null && user != null
                && context.memberships.containsKey(new MigrationInfo.MemberKey(existing.getProjectId(), user.getUserId()))) {
            action = mode == MigrationRun.Mode.INSERT_ONLY ? MigrationRow.Action.SKIP : MigrationRow.Action.UPDATE;
        }
        row.plan(action);
    }

    // ───────────────────────── 공통 ─────────────────────────

    private static void requireValues(MigrationRow row, MigrationField... fields) {
        for (MigrationField field : fields) {
            if (row.isBlank(field)) {
                row.addError(field, "", REQUIRED_MESSAGE);
            }
        }
    }

    /** 바꿀 수 없으면 오류를 붙이고 null */
    private static <T> T parse(MigrationRow row, MigrationField field, Supplier<T> parser) {
        try {
            return parser.get();
        } catch (IllegalArgumentException e) {
            row.addError(field, row.value(field), e.getMessage());
            return null;
        }
    }

    /**
     * 시작·종료일 형식, 짝, 순서. 투입 기간이면 투입률도 있어야 한다.
     * 날짜 형식이 틀린 열이 있으면 짝·순서는 보지 않는다(같은 원인으로 오류가 겹치지 않게).
     */
    private static void checkPeriod(MigrationRow row, MigrationField startField, MigrationField endField, String label) {
        int errorsBefore = row.getErrors().size();
        LocalDate start = parse(row, startField, () -> MigrationValues.date(row.value(startField)));
        LocalDate end = parse(row, endField, () -> MigrationValues.date(row.value(endField)));
        if (row.getErrors().size() > errorsBefore) {
            return;
        }
        boolean allocation = startField == MigrationField.ALLOCATION_START;
        if ((start == null) != (end == null)) {
            row.addError(label, row.value(startField) + " ~ " + row.value(endField),
                    allocation ? ALLOCATION_PAIR_MESSAGE : PERIOD_PAIR_MESSAGE);
        } else if (start != null && start.isAfter(end)) {
            row.addError(label, start + " ~ " + end, PERIOD_ORDER_MESSAGE);
        } else if (allocation && start != null && row.isBlank(MigrationField.ALLOCATION_RATE)) {
            row.addError(MigrationField.ALLOCATION_RATE, "", ALLOCATION_PAIR_MESSAGE);
        }
    }

    private static MigrationInfo.UserRef resolveUser(MigrationRow row, MigrationField field, Context context) {
        String value = row.value(field);
        if (value.isEmpty()) {
            return null;
        }
        List<MigrationInfo.UserRef> candidates = context.users.getOrDefault(MigrationValues.normalizeUsername(value), List.of());
        String problem = userProblem(candidates);
        if (problem != null) {
            row.addError(field, value, problem);
            return null;
        }
        return candidates.get(0);
    }

    /** 사용자 후보로 정할 수 없는 이유. 정할 수 있으면 null(반영 때도 같은 기준을 쓴다) */
    static String userProblem(List<MigrationInfo.UserRef> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return USER_NOT_FOUND_MESSAGE;
        }
        if (candidates.size() > 1) {
            return USER_AMBIGUOUS_MESSAGE;
        }
        return candidates.get(0).isEnabled() ? null : USER_DISABLED_MESSAGE;
    }
}
