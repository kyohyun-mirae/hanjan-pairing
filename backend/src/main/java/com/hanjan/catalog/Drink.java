package com.hanjan.catalog;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * 술 데이터 (resources/data/drinks.json, data-tools/build_data.py로 생성).
 *  - Category: 화면 대분류 (소주/맥주/전통주/와인/양주/기타) + 주세법 주종
 *  - Type:     술 종류. AI 페어링은 이 단위로 함 (예: 소주, 라거, 막걸리)
 *  - Product:  전통주 제품 (한국농수산식품유통공사_전통주정보)
 *
 * [DB] drink_category(id, name), drink_type(id, name, category_id, legal_type, abv_min, abv_max, description),
 *      drink_type_alias(type_id, alias), drink_type_tag(type_id, tag),
 *      drink_product(id, name, display_name, type_id, abv, volume_ml, description, features, brewery_name, brewery_address, homepage, awards)
 */
public final class Drink {

    private Drink() {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Category(String id, String name, List<String> legalTypes) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Type(String id, String name, String category, String legalType, List<String> aliases,
                       List<Double> abvRange, String abvSource, Double abvMedian, List<String> tags,
                       String description, int productCount) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Product(String id, String name, String displayName, String typeId, String legalType,
                          String legalTypeRaw, String legalTypeAlso, List<Double> abv, List<Double> volumeMl,
                          String description, String features, String notes, String awards, Brewery brewery) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Brewery(String name, String address, String homepage) {}

    /** drinks.json 전체 */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record DataFile(List<Category> categories, List<Type> types, List<Product> products) {}
}
