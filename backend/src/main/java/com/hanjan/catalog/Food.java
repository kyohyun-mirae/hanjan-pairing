package com.hanjan.catalog;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * 안주 (resources/data/foods.json, 식약처 음식 표준데이터의 대표식품 기준).
 * nutrition은 basis(보통 100g)당 값.
 *
 * [DB] food(id, name, category, source_category, code, kcal, protein, fat, carbohydrate, sugar, sodium, nutrition_basis),
 *      food_alias(food_id, alias), food_tag(food_id, tag)
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Food(String id, String name, List<String> aliases, String category, String sourceCategory,
                   String code, Nutrition nutrition, List<String> tags) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Nutrition(String basis, Double kcal, Double protein, Double fat,
                            Double carbohydrate, Double sugar, Double sodium) {}

    /** foods.json 전체. categories는 화면에 보여줄 분류 순서 */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record DataFile(Meta meta, List<Food> foods) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Meta(List<String> categories) {}
}
