package com.hanjan.cocktail;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 받아 온 칵테일을 DB에 저장 (한 트랜잭션).
 * 외부 API 호출은 오래 걸릴 수 있어서 CocktailImportService가 먼저 받아 오고, 저장만 여기서 짧게 함.
 */
@Service
public class CocktailWriter {

    private final CocktailRepository cocktailRepository;
    private final IngredientRepository ingredientRepository;

    public CocktailWriter(CocktailRepository cocktailRepository, IngredientRepository ingredientRepository) {
        this.cocktailRepository = cocktailRepository;
        this.ingredientRepository = ingredientRepository;
    }

    /** added: 새로 넣음, skipped: 이미 있어서 건너뜀, removedSamples: API 데이터로 바꾸면서 지운 예시 칵테일 수 */
    public record SaveResult(int added, int skipped, int removedSamples) {}

    /**
     * @param source API 또는 SAMPLE. API로 1개 이상 받으면 예시(SAMPLE) 칵테일은 지우고 진짜 데이터로 바꿈.
     *               이미 저장된 칵테일(같은 idDrink)은 건너뜀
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
        int skipped = 0;
        for (Cocktail c : cocktails) {
            if (!seenIds.add(c.id()) || cocktailRepository.existsById(c.id())) {
                skipped++;
                continue;
            }
            CocktailEntity entity = new CocktailEntity(c, source);
            Set<String> usedKeys = new HashSet<>();
            for (Cocktail.Ingredient i : c.ingredients()) {
                if (i.key().length() > 100 || !usedKeys.add(i.key())) continue;   // 같은 재료가 두 번 나오면 첫 번째만
                Ingredient ingredient = ingredientCache.computeIfAbsent(i.key(), key ->
                        ingredientRepository.findByNameEn(key)
                                .orElseGet(() -> ingredientRepository.save(new Ingredient(key, cut(i.label())))));
                entity.addIngredient(ingredient, i.amount());
            }
            cocktailRepository.save(entity);
            added++;
        }
        return new SaveResult(added, skipped, removedSamples);
    }

    private static String cut(String s) {
        return s.length() > 100 ? s.substring(0, 100) : s;
    }
}
