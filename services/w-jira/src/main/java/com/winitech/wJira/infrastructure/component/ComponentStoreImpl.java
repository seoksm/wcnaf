package com.winitech.wJira.infrastructure.component;

import com.winitech.wJira.domain.component.ComponentStore;
import com.winitech.wJira.domain.component.ProjectComponent;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class ComponentStoreImpl implements ComponentStore {

    private final ProjectComponentRepository projectComponentRepository;
    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    @Override
    public ProjectComponent store(ProjectComponent component) {
        return projectComponentRepository.save(component);
    }

    @Override
    public void delete(ProjectComponent component) {
        projectComponentRepository.delete(component);
    }

    @Override
    public void flush() {
        projectComponentRepository.flush();
    }

    @Override
    public void reassignIssues(UUID componentId, UUID replaceWithId) {
        MapSqlParameterSource params = new MapSqlParameterSource("from", componentId).addValue("to", replaceWithId);
        if (replaceWithId != null) {
            // 이미 대상 구성요소를 가진 이슈는 빼기만 하고, 나머지는 같은 자리(seq)에서 대상으로 바꾼다
            namedParameterJdbcTemplate.update("""
                    delete from issue_component ic
                    where ic.component_id = :from
                      and exists (select 1 from issue_component x where x.issue_id = ic.issue_id and x.component_id = :to)
                    """, params);
            namedParameterJdbcTemplate.update("update issue_component set component_id = :to where component_id = :from", params);
        } else {
            namedParameterJdbcTemplate.update("delete from issue_component where component_id = :from", params);
        }
    }
}
