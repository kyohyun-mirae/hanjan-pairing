package com.hanjan.admin;

import java.util.Arrays;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.hanjan.cocktail.CocktailImportService;
import com.hanjan.cocktail.CocktailImportService.ImportResult;
import com.hanjan.cocktail.CocktailService;
import com.hanjan.common.AdminPolicy;
import com.hanjan.common.ApiException;
import com.hanjan.user.CurrentUser;
import com.hanjan.user.User;

/**
 * 관리자 - 칵테일 데이터 (TheCocktailDB → DB)
 *  GET  /api/admin/cocktails/status            저장된 칵테일·재료 수
 *  POST /api/admin/cocktails/import?letters=a,b 첫 글자별로 API를 불러 DB에 추가 (이미 있는 칵테일은 건너뜀)
 */
@RestController
@RequestMapping("/api/admin/cocktails")
public class AdminCocktailController {

    private final AdminPolicy adminPolicy;
    private final CocktailService cocktailService;
    private final CocktailImportService importService;

    public AdminCocktailController(AdminPolicy adminPolicy, CocktailService cocktailService,
                                   CocktailImportService importService) {
        this.adminPolicy = adminPolicy;
        this.cocktailService = cocktailService;
        this.importService = importService;
    }

    public record StatusResponse(CocktailService.Status status, List<String> defaultLetters) {}

    @GetMapping("/status")
    public StatusResponse status(@CurrentUser User user) {
        adminPolicy.requireAdmin(user);
        return new StatusResponse(cocktailService.status(), CocktailImportService.DEFAULT_LETTERS);
    }

    /** letters를 비우면 기본 글자들(서버 시작 때와 같음) */
    @PostMapping("/import")
    public ImportResult importCocktails(@CurrentUser User user,
                                       @RequestParam(required = false) String letters) {
        adminPolicy.requireAdmin(user);
        return importService.importFromApi(parseLetters(letters));
    }

    private static List<String> parseLetters(String letters) {
        if (letters == null || letters.isBlank()) return CocktailImportService.DEFAULT_LETTERS;
        List<String> list = Arrays.stream(letters.toLowerCase().split("[,\\s]+"))
                .filter(s -> !s.isBlank())
                .distinct()
                .toList();
        if (list.isEmpty() || list.size() > 36 || list.stream().anyMatch(s -> !s.matches("[a-z0-9]"))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "영문 글자나 숫자를 쉼표로 구분해 입력하세요. (예: a,b,c)");
        }
        return list;
    }
}
