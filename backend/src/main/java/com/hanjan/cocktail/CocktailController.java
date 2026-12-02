package com.hanjan.cocktail;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 칵테일 목록·상세 (DB의 cocktail 테이블, TheCocktailDB에서 받아 저장한 것) */
@RestController
@RequestMapping("/api/cocktails")
public class CocktailController {

    private final CocktailService cocktailService;

    public CocktailController(CocktailService cocktailService) {
        this.cocktailService = cocktailService;
    }

    /** source: "API"(TheCocktailDB에서 받음) 또는 "SAMPLE"(예시 데이터) — 화면 하단 출처 문구에 사용 */
    public record CocktailListResponse(String source, List<Cocktail> cocktails) {}

    @GetMapping
    public CocktailListResponse list() {
        return new CocktailListResponse(cocktailService.source(), cocktailService.findAll());
    }

    @GetMapping("/{id}")
    public Cocktail detail(@PathVariable String id) {
        return cocktailService.findById(id);
    }
}
