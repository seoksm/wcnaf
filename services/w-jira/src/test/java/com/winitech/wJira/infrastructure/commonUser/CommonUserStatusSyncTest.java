package com.winitech.wJira.infrastructure.commonUser;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.winitech.common.application.commonFile.CommonUserFacade;
import com.winitech.common.domain.common.CommonUser;
import com.winitech.common.domain.common.CommonUserReader;
import com.winitech.common.domain.common.CommonUserServiceImpl;
import com.winitech.common.domain.common.CommonUserStore;
import com.winitech.common.infrastructure.common.CommonUserEventHandlerImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.kafka.support.Acknowledgment;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * D-5: wini-work는 사용자 사본(common_user)의 상태만 보고 사용 중지 계정을 후보에서 빼고 "(사용 중지)"로 표시한다.
 * 시스템서비스 사용자 CDC 메시지(op c/u)의 status가 사본에 그대로 들어가는지, 처리 후 오프셋을 커밋하는지 본다.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CommonUserStatusSyncTest {

    private static final UUID USER_ID = UUID.randomUUID();

    @Mock private CommonUserReader commonUserReader;
    @Mock private CommonUserStore commonUserStore;
    @Mock private Acknowledgment ack;

    private CommonUserEventHandlerImpl handler;

    @BeforeEach
    void setUp() {
        handler = new CommonUserEventHandlerImpl(new CommonUserFacade(new CommonUserServiceImpl(commonUserStore, commonUserReader)));
        when(commonUserStore.store(any(CommonUser.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void 사용_중지된_사용자의_정보_수정은_사본을_다시_사용으로_바꾸지_않는다() throws JsonProcessingException {
        givenCopy(CommonUser.Status.DISABLE);

        handler.wheneverCommonUserUpdated(message("u", "\"status\":\"DISABLE\""), ack);

        assertThat(storedStatus()).isEqualTo(CommonUser.Status.DISABLE);
        verify(ack).acknowledge();
    }

    @Test
    void 수정_메시지의_상태가_사용_중지면_사본도_사용_중지가_된다() throws JsonProcessingException {
        givenCopy(CommonUser.Status.ENABLE);

        handler.wheneverCommonUserUpdated(message("u", "\"status\":\"DISABLE\""), ack);

        assertThat(storedStatus()).isEqualTo(CommonUser.Status.DISABLE);
    }

    @Test
    void 다시_사용하면_사본도_사용으로_돌아온다() throws JsonProcessingException {
        givenCopy(CommonUser.Status.DISABLE);

        handler.wheneverCommonUserUpdated(message("u", "\"status\":\"ENABLE\""), ack);

        assertThat(storedStatus()).isEqualTo(CommonUser.Status.ENABLE);
    }

    @Test
    void 새_사용자는_메시지의_상태로_등록한다() throws JsonProcessingException {
        when(commonUserReader.getCommonUserByIdIfExists(USER_ID)).thenReturn(null);

        handler.wheneverCommonUserUpdated(message("c", "\"status\":\"DISABLE\""), ack);

        assertThat(storedStatus()).isEqualTo(CommonUser.Status.DISABLE);
    }

    @Test
    void 상태가_없는_예전_메시지는_이전과_같이_사용으로_둔다() throws JsonProcessingException {
        givenCopy(CommonUser.Status.DISABLE);

        handler.wheneverCommonUserUpdated(message("u", "\"joinStatus\":\"JOINED\""), ack);

        assertThat(storedStatus()).isEqualTo(CommonUser.Status.ENABLE);
    }

    @Test
    void 예전_필드_이름_systemStatus로_와도_받는다() throws JsonProcessingException {
        givenCopy(CommonUser.Status.ENABLE);

        handler.wheneverCommonUserUpdated(message("u", "\"systemStatus\":\"DISABLE\""), ack);

        assertThat(storedStatus()).isEqualTo(CommonUser.Status.DISABLE);
    }

    @Test
    void 해석하지_못한_메시지도_오프셋은_커밋한다() {
        assertThatThrownBy(() -> handler.wheneverCommonUserUpdated("{not json", ack))
                .isInstanceOf(JsonProcessingException.class);
        verify(ack).acknowledge();
        verify(commonUserStore, never()).store(any());
    }

    private void givenCopy(CommonUser.Status status) {
        CommonUser copy = CommonUser.builder().id(USER_ID).username("kim").fullName("김위니").status(status).build();
        when(commonUserReader.getCommonUserByIdIfExists(USER_ID)).thenReturn(copy);
        when(commonUserReader.getCommonUserById(USER_ID)).thenReturn(copy);
    }

    /** 시스템서비스 UserProducerImpl이 보내는 모양(UserCdcInfo) */
    private static String message(String op, String statusField) {
        String user = "{\"id\":\"" + USER_ID + "\",\"username\":\"kim\",\"firstName\":\"위니\",\"lastName\":\"김\","
                + "\"fullName\":\"김위니\",\"email\":\"kim@example.com\",\"departmentName\":\"플랫폼개발팀\","
                + statusField + ",\"organizationIds\":[],\"organizationCodes\":[]}";
        return "{\"op\":\"" + op + "\",\"ts_ms\":1764660000,\"before\":" + ("c".equals(op) ? "null" : user) + ",\"after\":" + user + "}";
    }

    private CommonUser.Status storedStatus() {
        ArgumentCaptor<CommonUser> captor = ArgumentCaptor.forClass(CommonUser.class);
        verify(commonUserStore).store(captor.capture());
        return captor.getValue().getStatus();
    }
}
