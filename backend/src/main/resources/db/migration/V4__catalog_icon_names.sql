-- Icon keys now use the names of the CatalogIcon enum (GIFT, CHOCOLATE, ...).
-- Converts the lower-case keys seeded in V1 and gives the seeded occasions an icon.

UPDATE categories SET icon_key = CASE icon_key
    WHEN 'chocolate' THEN 'CHOCOLATE'
    WHEN 'gift'      THEN 'GIFT'
    WHEN 'teddy'     THEN 'TEDDY'
    WHEN 'hamper'    THEN 'HAMPER'
    WHEN 'candy'     THEN 'SWEETS'
    ELSE NULL
END
WHERE icon_key IS NOT NULL;

UPDATE categories SET icon_key = 'RIBBON' WHERE slug = 'gift-boxes' AND icon_key = 'GIFT';

UPDATE occasions SET icon_key = CASE slug
    WHEN 'birthday'        THEN 'CAKE'
    WHEN 'anniversary'     THEN 'HEART'
    WHEN 'thank-you'       THEN 'FLOWER'
    WHEN 'just-because'    THEN 'LETTER'
    WHEN 'valentines'      THEN 'HEART'
    WHEN 'congratulations' THEN 'STAR'
END
WHERE icon_key IS NULL;
