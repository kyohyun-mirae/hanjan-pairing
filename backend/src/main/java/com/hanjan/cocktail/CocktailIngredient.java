package com.hanjan.cocktail;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * 칵테일-재료 연결 → cocktail_ingredient 테이블 (용량 포함)
 *  UNIQUE(cocktail_id, ingredient_id): 한 칵테일에 같은 재료가 두 번 들어가지 않게
 */
@Entity
@Table(name = "cocktail_ingredient",
        uniqueConstraints = @UniqueConstraint(columnNames = {"cocktail_id", "ingredient_id"}))
public class CocktailIngredient {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cocktail_id")
    private CocktailEntity cocktail;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ingredient_id")
    private Ingredient ingredient;

    /** ml로 바꾼 용량 (바꿀 수 없으면 원문, 예: "Top") */
    @Column(length = 50)
    private String amount;

    /** 레시피에 나온 순서 */
    @Column(name = "seq", nullable = false)
    private int position;

    protected CocktailIngredient() {}

    CocktailIngredient(CocktailEntity cocktail, Ingredient ingredient, String amount, int position) {
        this.cocktail = cocktail;
        this.ingredient = ingredient;
        this.amount = amount;
        this.position = position;
    }

    public Long getId() { return id; }
    public Ingredient getIngredient() { return ingredient; }
    public String getAmount() { return amount; }
    public int getPosition() { return position; }
}
