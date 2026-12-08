package com.hanjan.cocktail;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 받아 온 칵테일을 DB에 저장 (한 트랜잭션).
 * 외부 API 호출은 오래 걸릴 수 있어서 CocktailImportService가 먼저 받아 오고, 저장만 여기서 짧게 함.
 *  - 처음 보는 칵테일(새 idDrink): INSERT
 *  - 이미 있는 칵테일(같은 idDrink): 이름·조리법·재료를 API의 최신 내용으로 UPDATE (새로고침)
 */
@Service
public class CocktailWriter {

    private final CocktailRepository cocktailRepository;
    private final IngredientRepository ingredientRepository;

    public CocktailWriter(CocktailRepository cocktailRepository, IngredientRepository ingredientRepository) {
        this.cocktailRepository = cocktailRepository;
        this.ingredientRepository = ingredientRepository;
    }

    /** added: 새로 넣음, updated: 이미 있어서 최신 내용으로 바꿈, removedSamples: API 데이터로 바꾸면서 지운 예시 칵테일 수 */
    public record SaveResult(int added, int updated, int removedSamples) {}

    /**
     * @param source API 또는 SAMPLE. API로 1개 이상 받으면 예시(SAMPLE) 칵테일은 지우고 진짜 데이터로 바꿈.
     */
    @Transactional
    public SaveResult saveAll(List<Cocktail> cocktails, String source) {
        int removedSamples = 0;
        if ("API".equals(source) && !cocktails.isEmpty()) {
            List<CocktailEntity> samples = cocktailRepository.findBySource("SAMPLE");
            removedSamples = samples.size();
            cocktailRepository.deleteAll(samples);
            cocktailRepository.flush();   // 지우기를 먼저 반영 (같은 재료 연결을 다시 넣을 때 충돌 방지)
        }

        Map<String, Ingredient> ingredientCache = new HashMap<>();
        Set<String> seenIds = new HashSet<>();
        int added = 0;
        int updated = 0;
        for (Cocktail c : cocktails) {
            if (!seenIds.add(c.id())) continue;   // 같은 응답에 두 번 나온 칵테일은 한 번만

            Optional<CocktailEntity> existing = cocktailRepository.findById(c.id());
            CocktailEntity entity;
            if (existing.isPresent()) {
                entity = existing.get();
                entity.update(c, source);
                entity.clearIngredients();
                // Hibernate는 INSERT를 DELETE보다 먼저 실행하므로, 옛 재료 연결 삭제를 먼저 반영해
                // UNIQUE(cocktail_id, ingredient_id) 충돌을 막음
                cocktailRepository.flush();
                updated++;
            } else {
                entity = new CocktailEntity(c, source);
                added++;
            }

            Set<String> usedKeys = new HashSet<>();
            for (Cocktail.Ingredient i : c.ingredients()) {
                if (i.key().length() > 100 || !usedKeys.add(i.key())) continue;   // 같은 재료가 두 번 나오면 첫 번째만
                Ingredient ingredient = ingredientCache.computeIfAbsent(i.key(), key ->
                        ingredientRepository.findByNameEn(key)
                                .orElseGet(() -> ingredientRepository.save(new Ingredient(key, cut(i.label())))));
                ingredient.rename(cut(i.label()));
                entity.addIngredient(ingredient, i.amount());
            }
            cocktailRepository.save(entity);
        }
        return new SaveResult(added, updated, removedSamples);
    }

    private static String cut(String s) {
        return s.length() > 100 ? s.substring(0, 100) : s;
    }
}
