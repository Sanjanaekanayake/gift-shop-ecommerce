package giftshop.catalog;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Stores {@link CatalogIcon} by name. An unknown name in the database (for example an icon that was
 * removed from the enum) reads as "no icon" instead of making the whole category list fail.
 */
@Converter
public class CatalogIconConverter implements AttributeConverter<CatalogIcon, String> {

    @Override
    public String convertToDatabaseColumn(CatalogIcon icon) {
        return icon == null ? null : icon.name();
    }

    @Override
    public CatalogIcon convertToEntityAttribute(String storedName) {
        if (storedName == null) {
            return null;
        }
        try {
            return CatalogIcon.valueOf(storedName);
        } catch (IllegalArgumentException unknown) {
            return null;
        }
    }
}
