package com.oigit.admin.schedule.enums;

import com.oigit.admin.core.exception.ErrorCode;

public enum ScheduleErrorCode implements ErrorCode {

    JOB_NOT_FOUND(3005001, "定时任务不存在"),
    JOB_CODE_DUPLICATE(3005002, "任务编码已存在"),
    JOB_CRON_INVALID(3005003, "cron表达式无效"),
    JOB_RUNNER_NOT_SUPPORTED(3005004, "不支持的调用路由"),
    JOB_EXECUTION_FAILED(3005005, "定时任务执行失败"),
    JOB_DISABLED_TRIGGER_DENIED(3005006, "禁用状态的任务无法触发立即执行"),
    JOB_ENABLED_DELETE_DENIED(3005007, "请先禁用任务后再删除"),
    JOB_VERSION_CONFLICT(3005008, "任务已被其他操作修改，请刷新后重试"),
    JOB_TARGET_UNAVAILABLE(3005013, "本实例的任务执行入口不可用，请检查任务路由和部署配置");

    public static ErrorCode cronRequired() {
        return new com.oigit.admin.core.exception.ErrorCodeDetail(JOB_CRON_INVALID, "Cron 表达式不能为空");
    }

    public static ErrorCode invalidCron(String reason) {
        return new com.oigit.admin.core.exception.ErrorCodeDetail(JOB_CRON_INVALID, "Cron 表达式格式无效: " + reason);
    }

    private final int code;
    private final String msg;

    ScheduleErrorCode(int code, String msg) {
        this.code = code;
        this.msg = msg;
    }

    @Override
    public int getCode() {
        return code;
    }

    @Override
    public String getMsg() {
        return msg;
    }
}
