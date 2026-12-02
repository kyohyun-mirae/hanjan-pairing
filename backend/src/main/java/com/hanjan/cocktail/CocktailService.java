package com.hanjan.cocktail;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hanjan.common.ApiException;

/** 칵테일 조회 (DB에서 읽어 화면용 형태로 변환). 재료는 지연 로딩이라 읽기 트랜잭션 안에서 변환 */
@Service
@Transactional(readOnly = true)
public class CocktailService {

    private final CocktailRepository cocktailRepository;
    private final IngredientRepository ingredientRepository;

    public CocktailService(CocktailRepository cocktailRepository, IngredientRepository ingredientRepository) {
        this.cocktailRepository = cocktailRepository;
        this.ingredientRepository = ingredientRepository;
    }

    public List<Cocktail> findAll() {
        return cocktailRepository.findAllByOrderByNameEnAsc().stream().map(CocktailEntity::toDto).toList();
    }

    public Cocktail findById(String id) {
        return cocktailRepository.findById(id).map(CocktailEntity::toDto)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "칵테일을 찾을 수 없어요."));
    }

    /** API: TheCocktailDB에서 받은 데이터가 있음, SAMPLE: 예시만 있음, NONE: 비어 있음 */
    public String source() {
        if (cocktailRepository.countBySource("API") > 0) return "API";
        return cocktailRepository.count() > 0 ? "SAMPLE" : "NONE";
    }

    public record Status(long total, long apiCount, long sampleCount, long ingredientCount) {}

    public Status status() {
        return new Status(cocktailRepository.count(), cocktailRepository.countBySource("API"),
                cocktailRepository.countBySource("SAMPLE"), ingredientRepository.count());
    }
}
