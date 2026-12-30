package com.inmaytide.orbit.message.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.inmaytide.orbit.framework.core.enums.MessageSendMode;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.framework.security.SecurityUtils;
import com.inmaytide.orbit.message.constants.ReadStatus;
import com.inmaytide.orbit.message.domain.Message;
import com.inmaytide.orbit.message.domain.MessageRecipient;
import com.inmaytide.orbit.message.domain.MyMessagePagingQuery;
import com.inmaytide.orbit.message.repository.MessageRecipientRepository;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class InboxTests {

    /** Registers the mapped columns so the generated predicates can be inspected without a database. */
    @BeforeAll
    static void mapColumns() {
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "inbox");
        TableInfoHelper.initTableInfo(assistant, Message.class);
        TableInfoHelper.initTableInfo(assistant, MessageRecipient.class);
    }

    /** Verifies that one bounded write targets the signed-in user's live tenant messages only. */
    @Test
    void restrictsBatchUpdates() {
        var repository = mock(MessageRecipientRepository.class);
        var service = new RecipientServiceImpl(null, repository);
        try (var security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::getCurrentAuthenticatedUserId).thenReturn(Optional.of("owner"));
            security.when(SecurityUtils::getCurrentTenantId).thenReturn(Optional.of("tenant"));
            service.markInbox(List.of("one", "two"), ReadStatus.READ);
            var captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
            verify(repository).update(isNull(), captor.capture());
            var update = captor.getValue();
            assertThat(update.getSqlSegment()).contains("recipient =", "send_mode =", "message_id IN",
                    "deleted = 0", "tenant_id =", "read_status <>");
            assertThat(update.getSqlSet()).contains("read_status=", "read_status_time=");
            assertThat(update.getParamNameValuePairs().values()).contains("owner", "tenant", "one", "two",
                    MessageSendMode.SYSTEM, ReadStatus.READ);
        }
    }

    /** Verifies calendar boundaries and recipient filters on inbox pages. */
    @Test
    void restrictsInboxQuery() {
        var query = new MyMessagePagingQuery();
        query.setStart(Instant.parse("2026-12-24T16:00:00Z"));
        query.setBefore(Instant.parse("2026-12-25T16:00:00Z"));
        query.setReadingStatuses("UNREAD");
        query.setBusinessType("TENANT");
        query.setMessageTypes("TENANT_WELCOME");
        try (var security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::getCurrentAuthenticatedUserId).thenReturn(Optional.of("owner"));
            security.when(SecurityUtils::getCurrentTenantId).thenReturn(Optional.of("tenant"));
            var wrapper = query.toWrapper();
            assertThat(wrapper.getSqlSegment()).contains("created_at >=", "created_at <", "read_status in", "tenant_id =", "business_type =", "business IN");
            assertThat(wrapper.getParamNameValuePairs().values()).contains("owner", "tenant", "SYSTEM", "UNREAD", "TENANT", "TENANT_WELCOME",
                    query.getStart(), query.getBefore());
        }
    }

    /** Rejects unauthenticated writes and prevents empty selections from expanding to all records. */
    @Test
    void rejectsMissingOwner() {
        var repository = mock(MessageRecipientRepository.class);
        var service = new RecipientServiceImpl(null, repository);
        try (var security = mockStatic(SecurityUtils.class)) {
            assertThat(service.markInbox(List.of(), ReadStatus.READ)).isZero();
            assertThatThrownBy(() -> service.markInbox(List.of("one"), ReadStatus.UNREAD))
                    .isInstanceOf(ProblemDetailsException.class);
            verifyNoInteractions(repository);
        }
    }
}
