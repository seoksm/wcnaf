package com.winitech.wJira.infrastructure.project;

import com.winitech.wJira.domain.project.Project;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

/** 이름 중복은 DB 유일 인덱스(lower(btrim(name)))와 같은 기준으로 본다. 제외 조건 유무로 쿼리를 나눠 null 파라미터를 피한다 */
public interface ProjectRepository extends JpaRepository<Project, UUID> {

    Optional<Project> findByProjectKey(String projectKey);

    boolean existsByProjectKey(String projectKey);

    @Query("select count(p) > 0 from Project p where lower(trim(p.name)) = lower(trim(:name))")
    boolean existsByNormalizedName(@Param("name") String name);

    @Query("select count(p) > 0 from Project p where lower(trim(p.name)) = lower(trim(:name)) and p.id <> :excludeId")
    boolean existsByNormalizedNameExcluding(@Param("name") String name, @Param("excludeId") UUID excludeId);
}
