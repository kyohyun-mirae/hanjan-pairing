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
 *  POST /api/admin/cocktails/refresh           새로고침: 지금 DB에 있는 칵테일을 API에서 다시 받아 최신으로 갱신
 *  POST /api/admin/cocktails/import?letters=a,b 첫 글자를 골라 API에서 더 받아 옴 (이미 있는 칵테일은 갱신)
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

    /** 새로고침 (서버를 켤 때와 같은 동작) */
    @PostMapping("/refresh")
    public ImportResult refresh(@CurrentUser User user) {
        adminPolicy.requireAdmin(user);
        return importService.refresh();
    }

    /** letters를 비우면 기본 글자들 */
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
