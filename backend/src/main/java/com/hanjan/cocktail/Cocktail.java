package com.hanjan.cocktail;

import java.util.List;

/**
 * 칵테일. TheCocktailDB 응답을 화면에서 쓰기 좋게 바꾼 형태 (API 응답 모양)
 *
 * DB에는 3개 테이블로 나눠 저장
 *  - cocktail (CocktailEntity): id(= idDrink), name_en, name(한국어), category, glass, instructions, base, source
 *  - ingredient (Ingredient): id, name_en(UNIQUE), name(한국어)
 *  - cocktail_ingredient (CocktailIngredient): cocktail_id, ingredient_id, amount, seq(순서)  (칵테일-재료 N:M 연결)
 */
public record Cocktail(
        String id,
        String nameEn,
        String name,           // 한국어 이름 (매핑이 없으면 영어 그대로)
        String category,
        String glass,
        String instructions,
        boolean translated,    // 조리법이 한국어인지 (false면 API 원문 영어)
        String base,           // 베이스 술: 진/보드카/럼/데킬라/위스키/리큐어·기타
        List<Ingredient> ingredients) {

    /** key: 영어 소문자 재료명(재료 검색용), label: 화면 표시용 한국어, amount: ml로 바꾼 용량 */
    public record Ingredient(String key, String label, String amount) {}
}
