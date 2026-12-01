package com.promptproof.backend.run;

import com.promptproof.backend.hrassist.HrAssistProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
@EnableConfigurationProperties({HrAssistProperties.class, RunProperties.class})
public class RunConfig {

    /** One worker thread: runs execute one at a time, the rest wait in a bounded queue. */
    @Bean(name = "runTaskExecutor")
    public ThreadPoolTaskExecutor runTaskExecutor(RunProperties properties) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("eval-run-");
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(properties.queueCapacity());
        executor.setWaitForTasksToCompleteOnShutdown(false);
        return executor;
    }
}