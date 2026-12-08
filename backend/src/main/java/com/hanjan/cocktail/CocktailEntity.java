package com.hanjan.cocktail;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

/**
 * 칵테일 → cocktail 테이블. TheCocktailDB에서 받아 저장한 것 (기획서 4장)
 *  - id: TheCocktailDB의 idDrink (예시 데이터는 s01 같은 번호)
 *  - name: 화면에 보이는 한국어 이름 (번역표에 없으면 영어 그대로), name_en: 원래 이름
 *  - source: API(TheCocktailDB에서 받음) / SAMPLE(외부 호출이 안 될 때 넣은 예시)
 * 재료는 cocktail_ingredient 테이블로 연결 (칵테일 N : M 재료)
 */
@Entity
@Table(name = "cocktail")
public class CocktailEntity {

    @Id
    @Column(length = 20)
    private String id;

    @Column(name = "name_en", nullable = false, length = 100)
    private String nameEn;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 50)
    private String category;

    @Column(length = 50)
    private String glass;

    @Column(length = 4000)
    private String instructions;

    /** 조리법이 한국어인지 (false면 API 원문 영어) */
    @Column(nullable = false)
    private boolean translated;

    /** 베이스 술: 진/보드카/럼/데킬라/위스키/리큐어·기타 */
    @Column(length = 20)
    private String base;

    @Column(nullable = false, length = 10)
    private String source;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "cocktail", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<CocktailIngredient> ingredients = new ArrayList<>();

    protected CocktailEntity() {}

    public CocktailEntity(Cocktail c, String source) {
        this.id = c.id();
        this.nameEn = cut(c.nameEn(), 100);
        this.name = cut(c.name(), 100);
        this.category = cut(c.category(), 50);
        this.glass = cut(c.glass(), 50);
        this.instructions = cut(c.instructions(), 4000);
        this.translated = c.translated();
        this.base = c.base();
        this.source = source;
        this.createdAt = LocalDateTime.now();
    }

    /** 새로고침: API에서 다시 받은 내용으로 바꿈 (처음 저장한 시간은 유지) */
    public void update(Cocktail c, String source) {
        this.nameEn = cut(c.nameEn(), 100);
        this.name = cut(c.name(), 100);
        this.category = cut(c.category(), 50);
        this.glass = cut(c.glass(), 50);
        this.instructions = cut(c.instructions(), 4000);
        this.translated = c.translated();
        this.base = c.base();
        this.source = source;
    }

    /** 재료 연결을 모두 지움 (orphanRemoval → cocktail_ingredient에서 DELETE) */
    public void clearIngredients() {
        ingredients.clear();
    }

    public void addIngredient(Ingredient ingredient, String amount) {
        ingredients.add(new CocktailIngredient(this, ingredient, cut(amount, 50), ingredients.size()));
    }

    /** 화면에 보내는 형태로 변환 (응답 모양은 예전과 같음) */
    public Cocktail toDto() {
        return new Cocktail(id, nameEn, name, category, glass, instructions, translated, base,
                ingredients.stream()
                        .map(ci -> new Cocktail.Ingredient(ci.getIngredient().getNameEn(), ci.getIngredient().getName(), ci.getAmount()))
                        .toList());
    }

    private static String cut(String s, int max) {
        if (s == null) return null;
        return s.length() > max ? s.substring(0, max) : s;
    }

    public String getId() { return id; }
    public String getNameEn() { return nameEn; }
    public String getName() { return name; }
    public String getSource() { return source; }
    public List<CocktailIngredient> getIngredients() { return ingredients; }
}
