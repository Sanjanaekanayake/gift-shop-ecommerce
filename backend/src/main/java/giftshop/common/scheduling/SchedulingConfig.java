package giftshop.common.scheduling;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Turns on scheduled jobs (bag clean-up, email retries) and background event listeners (emails). */
@Configuration
@EnableScheduling
@EnableAsync
class SchedulingConfig {
}
