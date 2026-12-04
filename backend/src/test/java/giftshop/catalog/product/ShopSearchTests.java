package giftshop.catalog.product;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ShopSearchTests {

    @Test
    void searchWordsBecomePrefixMatches() {
        assertThat(ProductCatalogue.toSearchQuery("Dark choc")).isEqualTo("dark:* & choc:*");
    }

    @Test
    void onlyLettersAndDigitsReachTheDatabase() {
        assertThat(ProductCatalogue.toSearchQuery("teddy') | !x:* <->")).isEqualTo("teddy:* & x:*");
        assertThat(ProductCatalogue.toSearchQuery("   ")).isNull();
        assertThat(ProductCatalogue.toSearchQuery("&|!")).isNull();
        assertThat(ProductCatalogue.toSearchQuery(null)).isNull();
    }

    @Test
    void longSearchesAreCut() {
        assertThat(ProductCatalogue.toSearchQuery("a b c d e f g h").split(" & ")).hasSize(ProductCatalogue.MAX_SEARCH_WORDS);
    }

    @Test
    void unknownSortOrdersFallBackToFavourites() {
        assertThat(ProductCatalogue.SortOrder.fromParameter("price-low")).isEqualTo(ProductCatalogue.SortOrder.PRICE_LOW);
        assertThat(ProductCatalogue.SortOrder.fromParameter("PRICE-HIGH")).isEqualTo(ProductCatalogue.SortOrder.PRICE_HIGH);
        assertThat(ProductCatalogue.SortOrder.fromParameter("cheapest")).isEqualTo(ProductCatalogue.SortOrder.FEATURED);
        assertThat(ProductCatalogue.SortOrder.fromParameter(null)).isEqualTo(ProductCatalogue.SortOrder.FEATURED);
    }
}
