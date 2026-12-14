package com.oigit.admin.boot;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "com.oigit.admin")
@MapperScan({
    "com.oigit.admin.iam.infra.persistence.mapper",
    "com.oigit.admin.dict.infra.persistence.mapper",
    "com.oigit.admin.export.infra.persistence.mapper",
    "com.oigit.admin.operationaudit.infra.persistence.mapper",
    "com.oigit.admin.schedule.infra.persistence.mapper",
    "com.oigit.admin.workcalendar.infra.persistence.mapper",
    "com.oigit.admin.tablepreference.infra.persistence.mapper",
    "com.oigit.admin.queryscheme.infra.persistence.mapper"
})
public class AdminBootApplication {

    public static void main(String[] args) {
        SpringApplication.run(AdminBootApplication.class, args);
    }
}
