package com.winitech.wJira.infrastructure.issueLink;

import com.winitech.wJira.domain.issueLink.IssueLinkType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface IssueLinkTypeRepository extends JpaRepository<IssueLinkType, UUID> {

    List<IssueLinkType> findAllByOrderBySortSeqAsc();
}
