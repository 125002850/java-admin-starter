package com.oigit.admin.schedule.infra.provider;

import com.oigit.admin.schedule.infra.persistence.entity.ScheduleJobEntity;

public interface JobRunner {

    boolean supports(String invokeRoute);

    /** Checks local configuration without invoking the target. */
    default void validateTarget(ScheduleJobEntity job) throws Exception {
    }

    void execute(ScheduleJobEntity job) throws Exception;
}
