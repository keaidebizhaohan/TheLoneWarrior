package com.nantian.galaxy.lonewarrior.adp.biz.start;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * LoneWarrior AI 开发管理平台（COLA 4.0 架构）Spring Boot 启动入口。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@EnableJpaAuditing
@SpringBootApplication(scanBasePackages = {
        "com.nantian.galaxy.lonewarrior.adp",
        "com.alibaba.cola"
})
@EntityScan(basePackages = "com.nantian.galaxy.lonewarrior.adp.biz.infrastructure")
@EnableJpaRepositories(basePackages = "com.nantian.galaxy.lonewarrior.adp.biz.infrastructure")
public class LoneWarriorAdpApplication {

    public static void main(String[] args) {
        SpringApplication.run(LoneWarriorAdpApplication.class, args);
    }
}
