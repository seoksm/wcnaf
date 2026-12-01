package com.winitech.wJira.infrastructure.workCode;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.winitech.wJira.domain.workCode.WorkCode;
import com.winitech.wJira.domain.workCode.WorkCodeGroup;
import com.winitech.wJira.domain.workCode.WorkCodeSource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import javax.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * 시스템서비스 공통코드 API(GET /api/v1/system/code)를 API 게이트웨이 경유로 읽는다(설계문서 D-7).
 * - 요청한 사용자의 토큰·X-Menu-Id·X-Org-Id를 그대로 넘긴다. 사용자는 자기가 쓰는 wini-work 메뉴 권한으로 읽는다
 *   (system/code 조회 액션은 wini-work 모든 프로그램에 등록, D-8).
 * - 코드 API는 상위코드 UUID로만 하위 목록을 주므로 1단계에서 그룹코드를 찾고 하위 단계를 차례로 읽는다.
 *   이슈 유형은 2단계(LEVEL_*)가 계층이고 3단계가 유형이다(D-4).
 */
@Slf4j
@Component
public class SystemWorkCodeSource implements WorkCodeSource {

    private static final String CODE_PATH = "/api/v1/system/code";
    private static final String[] FORWARDED_HEADERS = {HttpHeaders.AUTHORIZATION, "X-Menu-Id", "X-Org-Id"};

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final String baseUrl;

    public SystemWorkCodeSource(RestTemplateBuilder restTemplateBuilder, ObjectMapper objectMapper,
                                @Value("${winitech.wini-work.gateway-base-url:http://localhost:28099}") String baseUrl) {
        this.restTemplate = restTemplateBuilder
                .setConnectTimeout(Duration.ofSeconds(2))
                .setReadTimeout(Duration.ofSeconds(5))
                .build();
        this.objectMapper = objectMapper;
        this.baseUrl = baseUrl;
    }

    private record SystemCode(UUID id, String code, String name, int orderNo, boolean used) {
    }

    @Override
    public List<WorkCode> fetch(WorkCodeGroup group) {
        HttpHeaders headers = forwardedHeaders();
        SystemCode root = list(null, headers).stream()
                .filter(code -> group.name().equals(code.code()))
                .findFirst()
                .orElseThrow(() -> new WorkCodeUnavailableException("공통코드 그룹이 없습니다: " + group, null));

        List<WorkCode> result = new ArrayList<>();
        List<SystemCode> secondLevel = list(root.id(), headers);
        if (group == WorkCodeGroup.WORK_ISSUE_TYPE) {
            // 계층 순서(2단계 정렬순서) → 유형 순서(3단계 정렬순서)로 정렬순서를 이어 붙인다
            for (SystemCode level : secondLevel) {
                for (SystemCode type : list(level.id(), headers)) {
                    result.add(new WorkCode(type.code(), type.name(), level.orderNo() * 1000 + type.orderNo(), type.used(), level.code()));
                }
            }
        } else {
            for (SystemCode code : secondLevel) {
                result.add(new WorkCode(code.code(), code.name(), code.orderNo(), code.used(), null));
            }
        }
        result.sort(Comparator.comparingInt(WorkCode::sortOrder));
        return result;
    }

    private List<SystemCode> list(UUID upperCodeId, HttpHeaders headers) {
        String url = UriComponentsBuilder.fromHttpUrl(baseUrl + CODE_PATH)
                .queryParamIfPresent("upperCodeId", java.util.Optional.ofNullable(upperCodeId))
                .toUriString();
        try {
            ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers), String.class);
            JsonNode body = objectMapper.readTree(response.getBody());
            if (!"SUCCESS".equals(body.path("result").asText())) {
                throw new WorkCodeUnavailableException("공통코드 조회 실패: " + body.path("message").asText(), null);
            }
            List<SystemCode> codes = new ArrayList<>();
            for (JsonNode node : body.path("data")) {
                codes.add(new SystemCode(
                        UUID.fromString(node.path("codeId").asText()),
                        node.path("code").asText(),
                        node.path("codeName").asText(),
                        node.path("codeOrderNo").asInt(0),
                        !"UNUSED".equals(node.path("codeUseStatus").asText())));
            }
            return codes;
        } catch (RestClientException | java.io.IOException | IllegalArgumentException e) {
            throw new WorkCodeUnavailableException("공통코드 조회 실패: " + e.getMessage(), e);
        }
    }

    /** 사용자 요청 안에서만 읽을 수 있다 - Kafka 수신 등에는 토큰이 없어 마지막 캐시만 쓴다(D-7) */
    private static HttpHeaders forwardedHeaders() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            throw new WorkCodeUnavailableException("사용자 요청이 없어 공통코드를 읽을 수 없습니다.", null);
        }
        HttpServletRequest request = attributes.getRequest();
        HttpHeaders headers = new HttpHeaders();
        for (String name : FORWARDED_HEADERS) {
            String value = request.getHeader(name);
            if (value != null && !value.isBlank()) {
                headers.set(name, value);
            }
        }
        if (!headers.containsKey(HttpHeaders.AUTHORIZATION)) {
            throw new WorkCodeUnavailableException("사용자 토큰이 없어 공통코드를 읽을 수 없습니다.", null);
        }
        return headers;
    }
}
