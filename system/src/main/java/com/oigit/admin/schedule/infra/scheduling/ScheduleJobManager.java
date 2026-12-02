package com.oigit.admin.schedule.infra.scheduling;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.oigit.admin.core.audit.OperationAuditFilter;
import com.oigit.admin.core.enums.EnableStatusEnum;
import com.oigit.admin.core.exception.BizException;
import com.oigit.admin.schedule.enums.ScheduleErrorCode;
import com.oigit.admin.schedule.infra.persistence.entity.ScheduleJobEntity;
import com.oigit.admin.schedule.infra.persistence.service.ScheduleJobLogService;
import com.oigit.admin.schedule.infra.persistence.mapper.ScheduleJobMapper;
import com.oigit.admin.schedule.infra.provider.JobRunner;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.TimeZone;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;

@Component
public class ScheduleJobManager implements com.oigit.admin.schedule.domain.gateway.JobScheduler {

    private static final Logger log = LoggerFactory.getLogger(ScheduleJobManager.class);
    private final TimeZone zone;

    private final ThreadPoolTaskScheduler taskScheduler;
    private final ScheduleJobMapper scheduleJobMapper;
    private final ScheduleJobLogService jobLogService;
    private final List<JobRunner> runners;
    private final ScheduleRequestLogCollector requestLogs;
    private final OperationAuditFilter operationAudit;
    private final Map<String, ScheduledFuture<?>> futures = new ConcurrentHashMap<>();

    public ScheduleJobManager(
            ThreadPoolTaskScheduler taskScheduler,
            ScheduleJobMapper scheduleJobMapper,
            ScheduleJobLogService jobLogService,
            List<JobRunner> runners,
            ScheduleRequestLogCollector requestLogs,
            OperationAuditFilter operationAudit,
            @org.springframework.beans.factory.annotation.Value("${platform.schedule.time-zone:Asia/Shanghai}") String timeZone) {
        this.taskScheduler = taskScheduler;
        this.scheduleJobMapper = scheduleJobMapper;
        this.jobLogService = jobLogService;
        this.runners = runners;
        this.requestLogs = requestLogs;
        this.operationAudit = operationAudit;
        this.zone = TimeZone.getTimeZone(java.time.ZoneId.of(timeZone));
    }

    @Order(Ordered.LOWEST_PRECEDENCE)
    @EventListener(ApplicationReadyEvent.class)
    void init() {
        List<ScheduleJobEntity> enabledJobs = scheduleJobMapper.selectList(
                new LambdaQueryWrapper<ScheduleJobEntity>()
                        .eq(ScheduleJobEntity::getStatus, EnableStatusEnum.ENABLE)
                        .and(w -> w.isNotNull(ScheduleJobEntity::getCronExpression)
                                .or()
                                .isNotNull(ScheduleJobEntity::getDefaultCron))
        );
        log.info("ScheduleJobManager loading {} enabled jobs on startup", enabledJobs.size());
        enabledJobs.forEach(this::scheduleEntity);
    }

    private void scheduleEntity(ScheduleJobEntity job) {
        String cron = resolveCron(job);
        if (cron == null) {
            log.warn("ScheduleJobManager skipping job [{}]: no cron expression configured", job.getJobCode());
            return;
        }

        cancelEntity(job.getJobCode());
        JobRunner runner = availableRunner(job);
        if (runner == null) {
            return;
        }

        try {
            CronTrigger trigger = new CronTrigger(cron, zone);
            Runnable task = () -> executeJob(job, runner);
            ScheduledFuture<?> future = taskScheduler.schedule(task, trigger);
            futures.put(job.getJobCode(), future);
            log.info("ScheduleJobManager scheduled job [{}] with cron [{}]", job.getJobCode(), cron);
        } catch (IllegalArgumentException e) {
            log.error("ScheduleJobManager failed to schedule job [{}]: invalid cron [{}]", job.getJobCode(), cron, e);
        }
    }

    private void cancelEntity(String jobCode) {
        ScheduledFuture<?> future = futures.remove(jobCode);
        if (future != null) {
            future.cancel(false);
            log.info("ScheduleJobManager cancelled job [{}]", jobCode);
        }
    }

    private JobRunner availableRunner(ScheduleJobEntity job) {
        try {
            for (JobRunner runner : runners) {
                if (runner.supports(job.getInvokeRoute())) {
                    runner.validateTarget(job);
                    return runner;
                }
            }
            log.warn("No scheduler runner available for job [{}]", job.getJobCode());
        } catch (Exception exception) {
            log.warn("Scheduler target unavailable for job [{}]: {}", job.getJobCode(),
                    exception.getClass().getSimpleName());
        }
        return null;
    }

    private void triggerEntity(ScheduleJobEntity job, JobRunner runner) {
        log.info("ScheduleJobManager triggering job [{}] immediately", job.getJobCode());
        OperationAuditFilter.DeferredAudit audit = operationAudit.deferCurrentRequest();
        try {
            taskScheduler.execute(() -> {
                boolean success = false;
                try {
                    success = executeJob(job, runner);
                } finally {
                    if (audit != null) {
                        audit.complete(success ? null : ScheduleErrorCode.JOB_EXECUTION_FAILED);
                    }
                }
            });
        } catch (RuntimeException exception) {
            if (audit != null) {
                audit.restoreRequestAudit();
            }
            throw exception;
        }
    }

    private boolean executeJob(ScheduleJobEntity job, JobRunner runner) {
        Long executionId;
        try {
            executionId = jobLogService.startExecution(job);
        } catch (RuntimeException exception) {
            log.error("Failed to start execution log for [{}]", job.getJobCode(), exception);
            return false;
        }
        String failure = null;
        var requestScope = requestLogs.open(job.getJobCode(), executionId);
        try (requestScope) {
            runner.execute(job);
        } catch (Exception exception) {
            failure = org.springframework.util.StringUtils.hasText(exception.getMessage())
                    ? exception.getMessage() : exception.getClass().getSimpleName();
            log.error("Job [{}] execution failed", job.getJobCode(), exception);
        }
        if (failure != null && failure.length() > 2000) {
            failure = failure.substring(0, 2000);
        }
        try {
            jobLogService.finishExecution(executionId, failure, requestScope.snapshot());
        } catch (RuntimeException exception) {
            // 完成日志落库失败不重新执行已完成的业务。
            log.error("Failed to finish execution log [{}] for [{}]", executionId, job.getJobCode(), exception);
        }
        return failure == null;
    }

    private String resolveCron(ScheduleJobEntity job) {
        if (StringUtils.hasText(job.getCronExpression())) {
            return job.getCronExpression();
        }
        if (StringUtils.hasText(job.getDefaultCron())) {
            return job.getDefaultCron();
        }
        return null;
    }

    public void scheduleJob(com.oigit.admin.schedule.domain.model.ScheduleJob job) {
        var entity = com.oigit.admin.schedule.infra.persistence.repository.ScheduleModelMapper.toEntity(job);
        afterCommit(() -> scheduleEntity(entity));
    }
    public void triggerJob(com.oigit.admin.schedule.domain.model.ScheduleJob job) {
        var entity = com.oigit.admin.schedule.infra.persistence.repository.ScheduleModelMapper.toEntity(job);
        JobRunner runner = availableRunner(entity);
        if (runner == null) {
            throw new BizException(ScheduleErrorCode.JOB_TARGET_UNAVAILABLE);
        }
        afterCommit(() -> triggerEntity(entity, runner));
    }
    public void cancelJob(String code) { afterCommit(() -> cancelEntity(code)); }
    private void afterCommit(Runnable action) {
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                new org.springframework.transaction.support.TransactionSynchronization() {
                    @Override public void afterCommit() { action.run(); }
                });
        } else action.run();
    }
}
