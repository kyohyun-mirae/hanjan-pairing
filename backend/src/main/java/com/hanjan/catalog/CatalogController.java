package com.hanjan.catalog;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.hanjan.common.ApiException;

@RestController
@RequestMapping("/api")
public class CatalogController {

    private final CatalogRepository catalogRepository;

    public CatalogController(CatalogRepository catalogRepository) {
        this.catalogRepository = catalogRepository;
    }

    /** 화면 목록용 술 종류. categoryName을 붙여서 프론트가 분류 칩을 바로 만들 수 있게 함 */
    public record DrinkItem(String id, String name, String categoryId, String categoryName, List<Double> abvRange,
                            List<String> aliases, List<String> tags, String description, int productCount) {}

    public record DrinkListResponse(List<Drink.Category> categories, List<DrinkItem> drinks) {}

    public record FoodListResponse(List<String> categories, List<Food> foods) {}

    /** 전통주 제품 목록 (종류 상세 화면용). 소개글은 길어서 목록에서는 뺌 */
    public record ProductItem(String id, String name, List<Double> abv, List<Double> volumeMl,
                              String features, String breweryName, String homepage) {}

    @GetMapping("/drinks")
    public DrinkListResponse drinks() {
        Map<String, Drink.Category> categories = catalogRepository.findDrinkCategories().stream()
                .collect(Collectors.toMap(Drink.Category::id, Function.identity()));
        List<DrinkItem> items = catalogRepository.findAllDrinkTypes().stream()
                .map(t -> {
                    Drink.Category c = categories.get(t.category());
                    return new DrinkItem(t.id(), t.name(), t.category(), c != null ? c.name() : t.category(),
                            t.abvRange(), t.aliases(), t.tags(), t.description(), t.productCount());
                })
                .toList();
        return new DrinkListResponse(catalogRepository.findDrinkCategories(), items);
    }

    @GetMapping("/drinks/{typeId}/products")
    public List<ProductItem> products(@PathVariable String typeId) {
        if (!catalogRepository.existsDrinkType(typeId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "술 종류를 찾을 수 없어요: " + typeId);
        }
        return catalogRepository.findProductsByType(typeId).stream()
                .map(p -> new ProductItem(p.id(), p.displayName(), p.abv(), p.volumeMl(), p.features(),
                        p.brewery() != null ? p.brewery().name() : null,
                        p.brewery() != null ? p.brewery().homepage() : null))
                .toList();
    }

    @GetMapping("/foods")
    public FoodListResponse foods() {
        return new FoodListResponse(catalogRepository.findFoodCategories(), catalogRepository.findAllFoods());
    }
}
