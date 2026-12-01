package com.winitech.wJira.domain.workCode;

import com.winitech.common.exception.IllegalStatusException;
import com.winitech.common.exception.InvalidParamException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 공통코드 서버 캐시(D-7). 그룹코드별로 10분 동안 메모리에 둔다.
 * - 사용자 토큰이 있어야 읽으므로 기동 때 미리 읽지 않고, 첫 요청·만료 뒤 요청에서 그 요청의 토큰으로 읽는다.
 * - 저장할 코드가 캐시에 없으면 한 번 다시 읽는다(관리자가 방금 추가한 코드 반영). 그래도 없으면 거부한다.
 * - 시스템서비스가 응답하지 않으면 마지막 캐시를 쓴다. 캐시가 비어 있으면 일시 오류로 안내한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WorkCodeCatalog {

    static final Duration TTL = Duration.ofMinutes(10);

    private final WorkCodeSource workCodeSource;
    private final Map<WorkCodeGroup, Entry> cache = new ConcurrentHashMap<>();
    private Clock clock = Clock.systemUTC();

    private record Entry(List<WorkCode> codes, Instant loadedAt) {
    }

    /** 화면 선택 목록·서버 검증이 같이 쓰는 목록(미사용 코드 포함) */
    public List<WorkCode> codes(WorkCodeGroup group) {
        Entry entry = cache.get(group);
        if (entry != null && entry.loadedAt().plus(TTL).isAfter(clock.instant())) {
            return entry.codes();
        }
        return reload(group, entry);
    }

    private List<WorkCode> reload(WorkCodeGroup group, Entry stale) {
        try {
            List<WorkCode> codes = List.copyOf(workCodeSource.fetch(group));
            cache.put(group, new Entry(codes, clock.instant()));
            return codes;
        } catch (WorkCodeSource.WorkCodeUnavailableException e) {
            if (stale != null) {
                log.warn("공통코드를 다시 읽지 못해 마지막 캐시를 씁니다: group={}, cause={}", group, e.getMessage());
                return stale.codes();
            }
            log.error("공통코드를 읽지 못했고 캐시도 비어 있습니다: group={}", group, e);
            throw new IllegalStatusException("공통코드(" + group.getDisplayName() + ")를 불러오지 못했습니다. 잠시 후 다시 시도하세요.");
        }
    }

    public Optional<WorkCode> find(WorkCodeGroup group, String code) {
        return codes(group).stream().filter(item -> item.code().equals(code)).findFirst();
    }

    /**
     * 저장할 코드 검증. 캐시에 없으면 한 번 다시 읽는다. requireUsed=true면 미사용 코드는 새로 고를 수 없다.
     * 값이 그대로인 기존 코드는 미사용이 되었어도 유지할 수 있도록 서비스가 requireUsed=false로 부른다.
     */
    public WorkCode require(WorkCodeGroup group, String code, boolean requireUsed) {
        Optional<WorkCode> found = find(group, code);
        if (found.isEmpty()) {
            found = reload(group, cache.get(group)).stream().filter(item -> item.code().equals(code)).findFirst();
        }
        WorkCode workCode = found.orElseThrow(() ->
                new InvalidParamException("등록되지 않은 " + group.getDisplayName() + "입니다(" + code + ")."));
        if (requireUsed && !workCode.used()) {
            throw new InvalidParamException("사용하지 않는 " + group.getDisplayName() + "입니다(" + workCode.name() + ").");
        }
        return workCode;
    }

    /** 표시 이름. 공통코드에서 지워진 코드는 코드값을 그대로 보인다(D-7) */
    public String displayName(WorkCodeGroup group, String code) {
        if (code == null) {
            return null;
        }
        try {
            return find(group, code).map(WorkCode::name).orElse(code);
        } catch (IllegalStatusException e) {
            return code;
        }
    }

    /** 우선순위 정렬용 정렬순서(C-13) */
    public Map<String, Integer> sortOrders(WorkCodeGroup group) {
        return codes(group).stream().collect(Collectors.toMap(WorkCode::code, WorkCode::sortOrder, (a, b) -> a));
    }

    void useClock(Clock testClock) {
        this.clock = testClock;
    }
}
