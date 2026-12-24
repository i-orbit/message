package com.inmaytide.orbit.message.timer;

import com.inmaytide.orbit.framework.scheduler.AbstractJob;
import com.inmaytide.orbit.message.domain.MessageDispatchDTO;
import com.inmaytide.orbit.message.service.MessageService;
import com.inmaytide.orbit.message.service.impl.MessageDispatchDelegator;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.time.StopWatch;
import org.quartz.JobExecutionContext;
import org.slf4j.Logger;

import java.util.List;

/**
 * @author inmaytide
 * @since 2026/12/23
 */
@Slf4j
public class ExternalMessageDispatcher extends AbstractJob {

    @Resource
    private MessageDispatchDelegator delegator;

    @Resource
    private MessageService messageService;

    @Override
    public String getId() {
        return "01a0ad857b007d9b9e6a42c8f351bd70";
    }

    @Override
    public Logger getLogger() {
        return log;
    }

    @Override
    public void exec(JobExecutionContext context, StopWatch stopWatch) {
        List<MessageDispatchDTO> messages = messageService.findDispatchableMessages();
        if (messages == null || messages.isEmpty()) {
            log.warn("No messages available for dispatch");
            return;
        }
        delegator.send(messages);
    }

}
