package com.hanjan.cocktail;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * cocktail 테이블.
 * 가진 재료로 만들 수 있는 칵테일을 DB에서 찾을 때 쿼리 예시:
 *   SELECT c.* FROM cocktail c
 *   WHERE NOT EXISTS (SELECT 1 FROM cocktail_ingredient ci
 *                     WHERE ci.cocktail_id = c.id AND ci.ingredient_id NOT IN (:ownedIds))
 * (지금은 목록이 작아서 화면에서 거름)
 */
public interface CocktailRepository extends JpaRepository<CocktailEntity, String> {

    List<CocktailEntity> findAllByOrderByNameEnAsc();

    /** 페어링 추천에서 목록에 있는 칵테일인지 확인 (한국어 이름) */
    boolean existsByName(String name);

    long countBySource(String source);

    List<CocktailEntity> findBySource(String source);
}
