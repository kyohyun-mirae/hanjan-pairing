package com.hanjan.cocktail;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 재료 → ingredient 테이블. 여러 칵테일이 같은 재료를 함께 씀
 *  - name_en: 영어 소문자 이름 (UNIQUE, "Lime juice"와 "lime juice"는 같은 재료) → 재료로 찾기에 사용
 *  - name: 화면 표시용 한국어 이름
 */
@Entity
@Table(name = "ingredient")
public class Ingredient {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name_en", nullable = false, unique = true, length = 100)
    private String nameEn;

    @Column(nullable = false, length = 100)
    private String name;

    protected Ingredient() {}

    public Ingredient(String nameEn, String name) {
        this.nameEn = nameEn;
        this.name = name;
    }

    /** 새로고침 때 한국어 이름표가 바뀌었으면 반영 */
    public void rename(String name) {
        if (name != null && !name.isBlank() && !name.equals(this.name)) {
            this.name = name.length() > 100 ? name.substring(0, 100) : name;
        }
    }

    public Long getId() { return id; }
    public String getNameEn() { return nameEn; }
    public String getName() { return name; }
}
