package giftshop.catalog.occasion;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/** Read-only occasion lookups for the rest of the catalogue (products are tagged with occasions). */
@Service
@Transactional(readOnly = true)
public class OccasionDirectory {

    private final OccasionRepository occasions;

    OccasionDirectory(OccasionRepository occasions) {
        this.occasions = occasions;
    }

    /** Every occasion, hidden ones included, in shop order. */
    public List<Occasion> all() {
        return occasions.findAllByOrderByDisplayOrderAscNameAsc();
    }

    public Optional<Occasion> findVisible(String slug) {
        return occasions.findBySlugAndActiveTrue(slug);
    }

    public Optional<Occasion> findBySlug(String slug) {
        return occasions.findBySlug(slug);
    }
}
