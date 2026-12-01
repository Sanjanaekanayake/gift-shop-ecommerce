package giftshop.catalog;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SlugsTests {

    @Test
    void makesReadableWebAddressesFromNames() {
        assertThat(Slugs.fromName("Gift boxes")).isEqualTo("gift-boxes");
        assertThat(Slugs.fromName("  Teddy Bears & Toys!  ")).isEqualTo("teddy-bears-and-toys");
        assertThat(Slugs.fromName("Crème Brûlée")).isEqualTo("creme-brulee");
        assertThat(Slugs.fromName("Mother's Day")).isEqualTo("mothers-day");
    }

    @Test
    void namesWithoutLettersOrDigitsGiveNoSlug() {
        assertThat(Slugs.fromName("🎁 !!")).isEmpty();
    }

    @Test
    void keepsTheSlugTheAdminTypedOtherwiseUsesTheName() {
        assertThat(Slugs.chooseSlug("  chocolates ", "Something else")).isEqualTo("chocolates");
        assertThat(Slugs.chooseSlug("", "Sweet treats")).isEqualTo("sweet-treats");
        assertThat(Slugs.chooseSlug(null, "Hampers")).isEqualTo("hampers");
    }

    @Test
    void longNamesAreCutWithoutATrailingHyphen() {
        String slug = Slugs.fromName("a".repeat(99) + " bbb");

        assertThat(slug).hasSize(99).doesNotEndWith("-");
    }
}
