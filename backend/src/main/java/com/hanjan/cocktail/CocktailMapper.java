package com.hanjan.cocktail;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * TheCocktailDB 응답 한 건(drinks[i]) → Cocktail 변환.
 * API는 영어만 주므로 한국어 이름·재료·조리법은 아래 표로 붙인다.
 * 실서비스: 표에 없는 칵테일은 저장할 때 AI로 한 번 번역해 [DB] name_ko / instructions_ko 컬럼에 넣으면 됨
 */
@Component
public class CocktailMapper {

    private static final Map<String, String> KO_NAME = Map.ofEntries(
            Map.entry("Gin Tonic", "진토닉"), Map.entry("Mojito", "모히토"), Map.entry("Margarita", "마가리타"),
            Map.entry("Cuba Libre", "쿠바 리브레"), Map.entry("Screwdriver", "스크루드라이버"),
            Map.entry("Black Russian", "블랙 러시안"), Map.entry("White Russian", "화이트 러시안"),
            Map.entry("Long Island Tea", "롱아일랜드 아이스티"), Map.entry("Long Island Iced Tea", "롱아일랜드 아이스티"),
            Map.entry("Daiquiri", "다이키리"), Map.entry("Whiskey Sour", "위스키 사워"), Map.entry("Old Fashioned", "올드 패션드"),
            Map.entry("Negroni", "네그로니"), Map.entry("Moscow Mule", "모스코 뮬"), Map.entry("Cosmopolitan", "코스모폴리탄"),
            Map.entry("Tequila Sunrise", "테킬라 선라이즈"), Map.entry("Pina Colada", "피냐 콜라다"));

    private static final Map<String, String> KO_HOW = Map.ofEntries(
            Map.entry("Gin Tonic", "얼음 잔에 진과 토닉워터를 붓고 라임 조각을 올려요."),
            Map.entry("Mojito", "민트, 설탕, 라임즙을 으깬 뒤 럼과 얼음을 넣고 탄산수를 채워요."),
            Map.entry("Margarita", "잔 테두리에 라임을 바르고 소금을 묻혀요. 나머지 재료는 얼음과 흔들어 따라요."),
            Map.entry("Cuba Libre", "얼음 잔에 럼과 라임즙을 붓고 콜라를 채워요."),
            Map.entry("Screwdriver", "얼음 잔에 보드카를 붓고 오렌지주스를 채워요."),
            Map.entry("Black Russian", "얼음 잔에 두 재료를 넣고 저어요."),
            Map.entry("White Russian", "얼음 잔에 보드카와 커피 리큐어를 붓고 생크림을 위에 띄워요."),
            Map.entry("Long Island Tea", "콜라를 뺀 재료를 얼음 잔에 넣고 콜라를 채운 뒤 저어요."),
            Map.entry("Daiquiri", "얼음과 흔들어 차갑게 식힌 잔에 따라요."),
            Map.entry("Whiskey Sour", "얼음과 흔들어 새 얼음을 담은 잔에 따라요."),
            Map.entry("Old Fashioned", "설탕에 비터와 물을 적셔 으깬 뒤 얼음과 버번을 넣고 저어요."),
            Map.entry("Negroni", "얼음과 저어 새 얼음 잔에 따르고 오렌지 껍질을 올려요."),
            Map.entry("Moscow Mule", "얼음 잔에 보드카와 라임즙을 붓고 진저비어를 채워요."),
            Map.entry("Cosmopolitan", "얼음과 흔들어 차갑게 식힌 잔에 따라요."),
            Map.entry("Tequila Sunrise", "얼음 잔에 데킬라와 오렌지주스를 붓고 그레나딘을 천천히 부어 가라앉혀요."),
            Map.entry("Pina Colada", "잘게 간 얼음과 함께 블렌더에 부드럽게 갈아요."));

    private static final Map<String, String> KO_INGREDIENT = Map.ofEntries(
            Map.entry("gin", "진"), Map.entry("vodka", "보드카"), Map.entry("light rum", "라이트 럼"),
            Map.entry("white rum", "화이트 럼"), Map.entry("dark rum", "다크 럼"), Map.entry("rum", "럼"),
            Map.entry("tequila", "데킬라"), Map.entry("bourbon", "버번"), Map.entry("blended whiskey", "위스키"),
            Map.entry("whiskey", "위스키"), Map.entry("scotch", "스카치 위스키"), Map.entry("triple sec", "트리플 섹"),
            Map.entry("cointreau", "쿠앵트로"), Map.entry("coffee liqueur", "커피 리큐어"), Map.entry("kahlua", "깔루아"),
            Map.entry("campari", "캄파리"), Map.entry("sweet vermouth", "스위트 베르무트"), Map.entry("dry vermouth", "드라이 베르무트"),
            Map.entry("tonic water", "토닉워터"), Map.entry("soda water", "탄산수"), Map.entry("carbonated water", "탄산수"),
            Map.entry("club soda", "탄산수"), Map.entry("lime", "라임"), Map.entry("lime juice", "라임즙"),
            Map.entry("lemon", "레몬"), Map.entry("lemon juice", "레몬즙"), Map.entry("mint", "민트"),
            Map.entry("sugar", "설탕"), Map.entry("sugar syrup", "설탕시럽"), Map.entry("powdered sugar", "슈가파우더"),
            Map.entry("coca-cola", "콜라"), Map.entry("cola", "콜라"), Map.entry("orange juice", "오렌지주스"),
            Map.entry("cranberry juice", "크랜베리주스"), Map.entry("pineapple juice", "파인애플주스"),
            Map.entry("grenadine", "그레나딘"), Map.entry("ginger beer", "진저비어"), Map.entry("coconut cream", "코코넛크림"),
            Map.entry("light cream", "생크림"), Map.entry("cream", "생크림"), Map.entry("milk", "우유"),
            Map.entry("angostura bitters", "앙고스투라 비터"), Map.entry("bitters", "비터"), Map.entry("salt", "소금"),
            Map.entry("water", "물"), Map.entry("ice", "얼음"), Map.entry("egg white", "달걀흰자"),
            Map.entry("orange peel", "오렌지 껍질"), Map.entry("orange", "오렌지"),
            Map.entry("maraschino cherry", "체리"), Map.entry("cherry", "체리"));

    private static final Map<String, String> KO_GLASS = Map.of(
            "Highball glass", "하이볼 잔", "Cocktail glass", "칵테일 잔", "Old-fashioned glass", "올드패션드 잔",
            "Collins glass", "콜린스 잔", "Copper Mug", "구리 머그", "Martini Glass", "마티니 잔");

    private static final Map<String, String> KO_CATEGORY = Map.of(
            "Ordinary Drink", "기본 칵테일", "Cocktail", "칵테일", "Punch / Party Drink", "파티 음료", "Shot", "샷");

    private static final Pattern MEASURE = Pattern.compile("^([\\d\\s/.]+)\\s*(oz|cl)\\b", Pattern.CASE_INSENSITIVE);

    public Cocktail fromApi(JsonNode d) {
        String nameEn = text(d, "strDrink");
        List<Cocktail.Ingredient> ingredients = new ArrayList<>();
        for (int i = 1; i <= 15; i++) {
            String name = text(d, "strIngredient" + i);
            if (name.isBlank()) continue;
            String key = name.trim().toLowerCase();
            ingredients.add(new Cocktail.Ingredient(key, KO_INGREDIENT.getOrDefault(key, name.trim()), toMl(text(d, "strMeasure" + i))));
        }
        String glass = text(d, "strGlass");
        String category = text(d, "strCategory");
        String koHow = KO_HOW.get(nameEn);
        return new Cocktail(
                text(d, "idDrink"),
                nameEn,
                KO_NAME.getOrDefault(nameEn, nameEn),
                KO_CATEGORY.getOrDefault(category, category),
                KO_GLASS.getOrDefault(glass, glass),
                koHow != null ? koHow : text(d, "strInstructions"),
                koHow != null,
                baseOf(ingredients),
                List.copyOf(ingredients));
    }

    /** "1 1/2 oz" → "45ml", "4 cl" → "40ml" (1oz ≈ 30ml). 변환할 수 없으면 원문 그대로 */
    static String toMl(String measure) {
        if (measure == null || measure.isBlank()) return "";
        String m = measure.trim();
        Matcher matcher = MEASURE.matcher(m);
        if (!matcher.find()) return m;
        double value = 0;
        for (String part : matcher.group(1).trim().split("\\s+")) {
            try {
                if (part.contains("/")) {
                    String[] f = part.split("/");
                    value += Double.parseDouble(f[0]) / Double.parseDouble(f[1]);
                } else {
                    value += Double.parseDouble(part);
                }
            } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
                return m;
            }
        }
        if (value <= 0 || Double.isInfinite(value) || Double.isNaN(value)) return m;
        int perUnit = matcher.group(2).equalsIgnoreCase("oz") ? 30 : 10;
        return Math.round(value * perUnit) + "ml";
    }

    private static String baseOf(List<Cocktail.Ingredient> ingredients) {
        List<String> keys = ingredients.stream().map(Cocktail.Ingredient::key).toList();
        if (keys.stream().anyMatch(k -> k.contains("tequila"))) return "데킬라";
        if (keys.contains("gin")) return "진";
        if (keys.stream().anyMatch(k -> k.contains("vodka"))) return "보드카";
        if (keys.stream().anyMatch(k -> k.contains("rum"))) return "럼";
        if (keys.stream().anyMatch(k -> k.contains("whisk") || k.contains("bourbon") || k.contains("scotch"))) return "위스키";
        return "리큐어·기타";
    }

    private static String text(JsonNode node, String field) {
        JsonNode v = node.get(field);
        return v == null || v.isNull() ? "" : v.asText("");
    }
}
