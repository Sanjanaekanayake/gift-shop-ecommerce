package giftshop.media;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Chooses where images are kept: Cloudflare R2 when its bucket is configured, otherwise the local folder. */
@Configuration
@EnableConfigurationProperties(MediaProperties.class)
class MediaConfig {

    private static final Logger log = LoggerFactory.getLogger(MediaConfig.class);

    @Bean
    ImageStorage imageStorage(MediaProperties properties) {
        if (properties.usesR2()) {
            log.info("Images are stored in R2 bucket {}", properties.r2().bucket());
            return new R2ImageStorage(properties.r2());
        }
        log.info("Images are stored in folder {}", properties.localFolder().toAbsolutePath().normalize());
        return new LocalFolderImageStorage(properties);
    }
}
