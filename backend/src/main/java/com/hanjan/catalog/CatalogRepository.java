package com.hanjan.catalog;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Repository;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 술·안주 기준 데이터.
 *
 * 데이터 출처 (data-tools/build_data.py가 공공데이터 CSV를 합쳐 JSON으로 만듦)
 *  - drinks.json: 주세법 주종 분류 + 한국농수산식품유통공사_전통주정보
 *  - foods.json : 식약처 전국통합식품영양성분정보(음식) 표준데이터
 *
 * [DB] 지금은 서버 시작 시 JSON을 메모리에 올려 두는 임시 구현.
 *      MySQL 연결 후에는 테이블이 비어 있을 때 이 JSON으로 한 번 채우고(초기 적재),
 *      DrinkTypeRepository / DrinkProductRepository / FoodRepository (JpaRepository)로 조회
 */
@Repository
public class CatalogRepository {

    private final List<Drink.Category> drinkCategories;
    private final List<Drink.Type> drinkTypes;
    private final List<Drink.Product> drinkProducts;
    private final List<Food> foods;
    private final List<String> foodCategories;
    private final Map<String, Drink.Type> typeByName;
    private final Map<String, Food> foodByName;

    public CatalogRepository(ObjectMapper objectMapper) {
        Drink.DataFile drinks = read(objectMapper, "data/drinks.json", Drink.DataFile.class);
        Food.DataFile foodFile = read(objectMapper, "data/foods.json", Food.DataFile.class);
        this.drinkCategories = List.copyOf(drinks.categories());
        this.drinkTypes = List.copyOf(drinks.types());
        this.drinkProducts = List.copyOf(drinks.products());
        this.foods = List.copyOf(foodFile.foods());
        this.foodCategories = foodFile.meta() != null && foodFile.meta().categories() != null
                ? List.copyOf(foodFile.meta().categories())
                : foods.stream().map(Food::category).distinct().toList();
        this.typeByName = drinkTypes.stream().collect(Collectors.toUnmodifiableMap(Drink.Type::name, Function.identity()));
        this.foodByName = foods.stream().collect(Collectors.toUnmodifiableMap(Food::name, Function.identity(), (a, b) -> a));
    }

    private static <T> T read(ObjectMapper objectMapper, String path, Class<T> type) {
        try (InputStream in = new ClassPathResource(path).getInputStream()) {
            return objectMapper.readValue(in, type);
        } catch (IOException e) {
            throw new UncheckedIOException(path + " 파일을 읽지 못했어요.", e);
        }
    }

    public List<Drink.Category> findDrinkCategories() { return drinkCategories; }
    public List<Drink.Type> findAllDrinkTypes() { return drinkTypes; }
    public List<Food> findAllFoods() { return foods; }
    public List<String> findFoodCategories() { return foodCategories; }

    public List<Drink.Product> findProductsByType(String typeId) {
        return drinkProducts.stream().filter(p -> p.typeId().equals(typeId)).toList();
    }

    /** AI 페어링 후보 이름 (술은 종류 이름, 안주는 대표식품 이름) */
    public List<String> drinkNames() { return drinkTypes.stream().map(Drink.Type::name).toList(); }
    public List<String> foodNames() { return foods.stream().map(Food::name).toList(); }

    public boolean existsDrink(String name) { return typeByName.containsKey(name); }
    public boolean existsFood(String name) { return foodByName.containsKey(name); }
    public boolean existsDrinkType(String id) { return drinkTypes.stream().anyMatch(t -> t.id().equals(id)); }
}
