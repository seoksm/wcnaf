package com.winitech.wJira.interfaces.inboundAdapter.web.component;

import com.winitech.common.annotation.ForceDefaultTenant;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.response.CommonResponse;
import com.winitech.wJira.application.component.ComponentFacade;
import com.winitech.wJira.domain.component.ComponentCommand;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ComponentApi;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ComponentFormRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ComponentIdResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ComponentOverviewResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.VersionResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** 구성요소(SCR-PAD-05) */
@RestController
@ForceDefaultTenant
@RequiredArgsConstructor
public class ComponentApiController implements ComponentApi {

    private static final ComponentDtoMapper MAPPER = ComponentDtoMapper.INSTANCE;

    private final ComponentFacade componentFacade;

    @Override
    public CommonResponse<ComponentOverviewResponseDto> searchAllComponent(String projectKey) {
        return CommonResponse.success(MAPPER.toOverviewResponseDto(componentFacade.getComponents(projectKey)));
    }

    @Override
    public CommonResponse<ComponentIdResponseDto> registerComponent(String projectKey, ComponentFormRequestDto dto) {
        UUID componentId = componentFacade.postComponent(projectKey, form(dto));
        return CommonResponse.success(ComponentIdResponseDto.builder().componentId(componentId).build());
    }

    @Override
    public CommonResponse<VersionResponseDto> modifyComponent(String projectKey, UUID componentId, ComponentFormRequestDto dto) {
        Long version = componentFacade.reviseComponent(projectKey, componentId, form(dto));
        return CommonResponse.success(VersionResponseDto.builder().version(version).build());
    }

    @Override
    public CommonResponse<String> removeComponent(String projectKey, UUID componentId, UUID replaceWith) {
        componentFacade.removeComponent(projectKey, componentId, replaceWith);
        return CommonResponse.success("OK");
    }

    private static ComponentCommand.FormCommand form(ComponentFormRequestDto dto) {
        if (dto == null) {
            throw new InvalidParamException("구성요소 정보를 입력하세요.");
        }
        return MAPPER.toFormCommand(dto);
    }
}
