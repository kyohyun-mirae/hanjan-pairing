package com.hanjan.cocktail;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/** ingredient 테이블 */
public interface IngredientRepository extends JpaRepository<Ingredient, Long> {

    Optional<Ingredient> findByNameEn(String nameEn);
}
