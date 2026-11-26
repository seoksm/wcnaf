package com.winitech.wJira;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * wini-work(이슈·프로젝트 관리) 서비스 진입점.
 * 내부 서비스 코드명은 w-jira (폴더/DB/API 경로 /api/v1/w-jira), 화면·문서 표시명은 wini-work.
 */
@SpringBootApplication(
        scanBasePackages = "com.winitech"   // 기본적으로 Application의 패키지 및 하위패키지의 컴포넌트를 검색하지만,
                                            // common을 추가로 검색하기 위해서 전체에서 검색 하도록 변경
)
@EnableJpaRepositories(basePackages = "com.winitech.**.infrastructure")
@EntityScan(basePackages = "com.winitech.**.domain")
public class WJiraApplication {

    public static void main(String[] args) {
        SpringApplication.run(WJiraApplication.class, args);
    }

}
