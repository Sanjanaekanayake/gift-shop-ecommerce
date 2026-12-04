package giftshop.content;

import giftshop.common.web.ConflictException;
import giftshop.common.web.InvalidFieldException;
import giftshop.common.web.NotFoundException;
import giftshop.media.ImageUploads;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Admin changes to banners, and the banners showing in the shop right now. */
@Service
@Transactional
class BannerAdministration {

    static final String IMAGE_FOLDER = "banners";
    private static final Logger log = LoggerFactory.getLogger(BannerAdministration.class);

    private final BannerRepository banners;
    private final ImageUploads images;
    private final Clock clock;

    BannerAdministration(BannerRepository banners, ImageUploads images, Clock clock) {
        this.banners = banners;
        this.images = images;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    List<Banner> showingNow() {
        var now = clock.instant();
        return banners.findByActiveTrueOrderByDisplayOrderAsc().stream().filter(banner -> banner.isShowingAt(now)).toList();
    }

    @Transactional(readOnly = true)
    List<Banner> listAll() {
        return banners.findAllByOrderByPlacementAscDisplayOrderAsc();
    }

    @Transactional(readOnly = true)
    Banner get(UUID id) {
        return banners.findById(id).orElseThrow(() -> new NotFoundException("This banner no longer exists."));
    }

    Banner create(BannerRequest request) {
        checkSchedule(request);
        Banner banner = banners.save(Banner.create(request, banners.findHighestDisplayOrder() + 1));
        log.info("Created banner {}", banner.getId());
        return banner;
    }

    Banner update(UUID id, BannerRequest request) {
        checkSchedule(request);
        Banner banner = get(id);
        banner.applyDetails(request);
        return banner;
    }

    void delete(UUID id) {
        Banner banner = get(id);
        images.deleteAfterCommit(banner.getImageKey());
        banners.delete(banner);
        log.info("Deleted banner {}", id);
    }

    Banner replaceImage(UUID id, MultipartFile upload) {
        Banner banner = get(id);
        String key = images.store(upload, IMAGE_FOLDER);
        images.deleteAfterCommit(banner.replaceImage(key));
        return banner;
    }

    Banner removeImage(UUID id) {
        Banner banner = get(id);
        images.deleteAfterCommit(banner.replaceImage(null));
        return banner;
    }

    void arrange(List<UUID> orderedIds) {
        Map<UUID, Banner> byId = banners.findAll().stream().collect(Collectors.toMap(Banner::getId, Function.identity()));
        if (orderedIds.size() != byId.size() || !new HashSet<>(orderedIds).equals(byId.keySet())) {
            throw new ConflictException("The banner list has changed since it was loaded. Reload the page and try again.");
        }
        for (int position = 0; position < orderedIds.size(); position++) {
            byId.get(orderedIds.get(position)).moveTo(position);
        }
    }

    private static void checkSchedule(BannerRequest request) {
        if (request.startsAt() != null && request.endsAt() != null && !request.endsAt().isAfter(request.startsAt())) {
            throw new InvalidFieldException("endsAt", "The end must be after the start.");
        }
    }
}
