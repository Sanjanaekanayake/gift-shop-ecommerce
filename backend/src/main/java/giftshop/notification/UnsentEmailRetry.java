package giftshop.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.IncompleteEventPublications;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Every few minutes, hands events whose listener failed (for example because the mail server was down)
 * to their listeners again. Together with storing events with the order, this is the transactional outbox.
 */
@Component
class UnsentEmailRetry {

    private static final Logger log = LoggerFactory.getLogger(UnsentEmailRetry.class);
    static final Duration RETRY_AFTER = Duration.ofMinutes(5);

    private final IncompleteEventPublications incomplete;

    UnsentEmailRetry(IncompleteEventPublications incomplete) {
        this.incomplete = incomplete;
    }

    @Scheduled(fixedDelayString = "PT5M", initialDelayString = "PT2M")
    void retry() {
        try {
            incomplete.resubmitIncompletePublicationsOlderThan(RETRY_AFTER);
        } catch (RuntimeException failure) {
            log.warn("Could not retry unsent emails: {}", failure.getMessage());
        }
    }
}
