package com.oigit.admin.schedule;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.oigit.admin.core.audit.OperationAuditAction;
import com.oigit.admin.core.audit.OperationAuditFilter;
import com.oigit.admin.core.audit.OperationAuditMetadata;
import com.oigit.admin.core.audit.OperationAuditRequestAttributes;
import com.oigit.admin.core.audit.OperationAuditWriter;
import com.oigit.admin.core.logging.HttpLoggingProperties;
import com.oigit.admin.core.operator.ClientIpResolver;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import static org.assertj.core.api.Assertions.assertThat;
import com.oigit.admin.core.exception.BizException;
import com.oigit.admin.schedule.domain.model.ScheduleJob;
import com.oigit.admin.schedule.enums.ScheduleErrorCode;
import com.oigit.admin.schedule.infra.provider.JobRunner;
import com.oigit.admin.schedule.infra.scheduling.ScheduleRequestLogCollector;
import org.mockito.ArgumentCaptor;
import java.util.concurrent.RejectedExecutionException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import com.oigit.admin.schedule.infra.persistence.mapper.ScheduleJobMapper;
import com.oigit.admin.schedule.infra.persistence.service.ScheduleJobLogService;
import com.oigit.admin.schedule.infra.scheduling.ScheduleJobManager;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.scheduling.Trigger;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import static org.mockito.Mockito.*;

class ScheduleCommitTests {
    @Test void commitsRunningBeforeExecutionAndFinishesSameLogAfterFailure() throws Exception {
        var scheduler = mock(ThreadPoolTaskScheduler.class);
        var logs = mock(ScheduleJobLogService.class);
        var runner = mock(JobRunner.class);
        when(runner.supports(any())).thenReturn(true);
        when(logs.startExecution(any())).thenReturn(7L);
        doAnswer(invocation -> { invocation.<Runnable>getArgument(0).run(); return null; })
                .when(scheduler).execute(any(Runnable.class));
        doThrow(new IllegalStateException("业务失败")).when(runner).execute(any());
        var manager = new ScheduleJobManager(scheduler, mock(ScheduleJobMapper.class), logs, List.of(runner), requestLogs(), mock(OperationAuditFilter.class), "Asia/Shanghai");
        manager.triggerJob(new ScheduleJob());
        var order = inOrder(logs, runner);
        order.verify(logs).startExecution(any());
        order.verify(runner).execute(any());
        order.verify(logs).finishExecution(eq(7L), eq("业务失败"), any());
        reset(logs, runner);
        when(runner.supports(any())).thenReturn(true);
        when(logs.startExecution(any())).thenThrow(new IllegalStateException("日志写入失败"));
        manager.triggerJob(new ScheduleJob());
        verify(runner, never()).execute(any());
        verify(logs, never()).finishExecution(any(), any(), any());
    }

    @Test void rollsBackWithoutRegisteringOrCancellingTasks() {
        var scheduler = mock(ThreadPoolTaskScheduler.class);
        var runner = mock(JobRunner.class);
        when(runner.supports(any())).thenReturn(true);
        var manager = new ScheduleJobManager(scheduler, mock(ScheduleJobMapper.class),
                mock(ScheduleJobLogService.class), List.of(runner), requestLogs(),
                mock(OperationAuditFilter.class), "Asia/Shanghai");
        var job = new ScheduleJob(); job.setJobCode("commit-test"); job.setDefaultCron("0 0 9 * * *");
        TransactionSynchronizationManager.initSynchronization();
        try {
            manager.scheduleJob(job);
            verifyNoInteractions(scheduler);
            // Clearing a rolled-back synchronization never calls afterCommit.
        } finally { TransactionSynchronizationManager.clearSynchronization(); }
        verifyNoInteractions(scheduler);
        TransactionSynchronizationManager.initSynchronization();
        try {
            doReturn(mock(ScheduledFuture.class)).when(scheduler).schedule(any(Runnable.class), any(Trigger.class));
            manager.scheduleJob(job);
            verify(scheduler, never()).schedule(any(Runnable.class), any(Trigger.class));
            TransactionSynchronizationManager.getSynchronizations().forEach(sync -> sync.afterCommit());
            verify(scheduler).schedule(any(Runnable.class), any(Trigger.class));
        } finally { TransactionSynchronizationManager.clearSynchronization(); }
    }

    @Test void unavailableTargetIsNeitherScheduledNorQueued() throws Exception {
        var scheduler = mock(ThreadPoolTaskScheduler.class);
        var runner = mock(JobRunner.class);
        when(runner.supports(any())).thenReturn(true);
        doThrow(new NoSuchMethodException()).when(runner).validateTarget(any());
        var manager = new ScheduleJobManager(scheduler, mock(ScheduleJobMapper.class),
                mock(ScheduleJobLogService.class), List.of(runner), requestLogs(),
                mock(OperationAuditFilter.class), "Asia/Shanghai");
        var job = new ScheduleJob();
        job.setJobCode("missing-target");
        job.setDefaultCron("0 0 9 * * *");

        manager.scheduleJob(job);
        assertThatThrownBy(() -> manager.triggerJob(job))
                .isInstanceOf(BizException.class).hasMessage(ScheduleErrorCode.JOB_TARGET_UNAVAILABLE.getMsg());
        verifyNoInteractions(scheduler);
        verify(runner, never()).execute(any());
    }

    @Test void triggerAuditRecordsExecutionFailureOnlyAfterQueuedTaskFinishes() throws Exception {
        var scheduler = mock(ThreadPoolTaskScheduler.class);
        var logs = mock(ScheduleJobLogService.class);
        var runner = mock(JobRunner.class);
        var writer = mock(OperationAuditWriter.class);
        var filter = auditFilter(writer);
        when(runner.supports(any())).thenReturn(true);
        when(logs.startExecution(any())).thenReturn(7L);
        doThrow(new IllegalStateException("业务失败")).when(runner).execute(any());
        var manager = new ScheduleJobManager(scheduler, mock(ScheduleJobMapper.class),
                logs, List.of(runner), requestLogs(), filter, "Asia/Shanghai");
        var task = ArgumentCaptor.forClass(Runnable.class);

        bindAuditRequest();
        try {
            manager.triggerJob(new ScheduleJob());
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
        verify(scheduler).execute(task.capture());
        verifyNoInteractions(writer);
        task.getValue().run();
        verify(writer).write(argThat(command ->
                command.resultCode() == ScheduleErrorCode.JOB_EXECUTION_FAILED.getCode()));
    }

    @Test void rejectedSubmissionRestoresTheHttpAttemptAudit() {
        var scheduler = mock(ThreadPoolTaskScheduler.class);
        var runner = mock(JobRunner.class);
        var writer = mock(OperationAuditWriter.class);
        var filter = auditFilter(writer);
        when(runner.supports(any())).thenReturn(true);
        doThrow(new RejectedExecutionException()).when(scheduler).execute(any(Runnable.class));
        var manager = new ScheduleJobManager(scheduler, mock(ScheduleJobMapper.class),
                mock(ScheduleJobLogService.class), List.of(runner), requestLogs(), filter, "Asia/Shanghai");

        var request = bindAuditRequest();
        try {
            assertThatThrownBy(() -> manager.triggerJob(new ScheduleJob()))
                    .isInstanceOf(RejectedExecutionException.class);
            assertThat(request.getAttribute(OperationAuditRequestAttributes.METADATA)).isNotNull();
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
        verifyNoInteractions(writer);
    }

    private static OperationAuditFilter auditFilter(OperationAuditWriter writer) {
        var beans = new StaticListableBeanFactory();
        beans.addBean("auditWriter", writer);
        return new OperationAuditFilter(beans.getBeanProvider(OperationAuditWriter.class),
                new ObjectMapper(), new HttpLoggingProperties(), beans.getBeanProvider(ClientIpResolver.class));
    }

    private static MockHttpServletRequest bindAuditRequest() {
        var request = new MockHttpServletRequest("POST", "/api/system/schedule/job/trigger");
        request.setAttribute(OperationAuditRequestAttributes.METADATA,
                new OperationAuditMetadata("system.schedule", "定时任务", OperationAuditAction.EXECUTE, "立刻执行"));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        return request;
    }

    private static ScheduleRequestLogCollector requestLogs() {
        return new ScheduleRequestLogCollector(new ObjectMapper().findAndRegisterModules());
    }
}
