package com.hanjan.cocktail;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hanjan.common.ApiException;

/**
 * TheCocktailDB API로 칵테일을 받아 DB(cocktail / ingredient / cocktail_ingredient)에 저장.
 *  - 호출 API: GET {base-url}search.php?f={첫 글자} → drinks[] (재료 strIngredient1~15, 용량 strMeasure1~15)
 *  - 서버 시작 시: 매번 API를 불러 DB를 최신 데이터로 맞춤 (새 칵테일은 추가, 이미 있는 칵테일은 내용 갱신)
 *      실패하면 DB에 있던 데이터를 그대로 씀. 화면의 목록·상세 요청은 항상 DB에서만 읽음
 *  - 관리자 새로고침: 서버 시작 때와 같은 방식으로 다시 받아 옴 (POST /api/admin/cocktails/refresh)
 *  - 관리자 추가 받기: 글자를 골라 더 받아 옴 (POST /api/admin/cocktails/import)
 *  - 외부 호출이 안 되고 DB도 비어 있으면 같은 응답 형식의 예시 파일(resources/data/cocktails-sample.json)을 저장
 */
@Service
public class CocktailImportService implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CocktailImportService.class);

    /** 서버 시작 때 받아 오는 첫 글자들 (전부 받으면 수백 개라 자주 쓰는 칵테일이 많은 글자만) */
    public static final List<String> DEFAULT_LETTERS = List.of("a", "b", "c", "d", "g", "l", "m", "n", "o", "p", "s", "t", "w");

    private final CocktailRepository cocktailRepository;
    private final CocktailWriter writer;
    private final CocktailMapper mapper;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final boolean syncOnStartup;

    public CocktailImportService(CocktailRepository cocktailRepository, CocktailWriter writer, CocktailMapper mapper,
                                 ObjectMapper objectMapper,
                                 @Value("${app.cocktail.base-url}") String baseUrl,
                                 @Value("${app.cocktail.sync-on-startup:true}") boolean syncOnStartup) {
        this.cocktailRepository = cocktailRepository;
        this.writer = writer;
        this.mapper = mapper;
        this.objectMapper = objectMapper;
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
        this.syncOnStartup = syncOnStartup;
    }

    /**
     * fetched: API에서 받은 수, added: 새로 저장한 수, updated: 이미 있어서 최신 내용으로 갱신한 수,
     * failedLetters: 호출에 실패한 글자
     */
    public record ImportResult(int fetched, int added, int updated, int removedSamples, List<String> failedLetters,
                               long total) {}

    /** 서버를 켤 때마다 API를 불러 DB를 최신으로 맞춤. 실패해도 서버는 뜨고, DB에 있던 데이터를 그대로 씀 */
    @Override
    public void run(ApplicationArguments args) {
        if (syncOnStartup) {
            try {
                ImportResult r = refresh();
                log.info("TheCocktailDB에서 칵테일 {}개를 받아 새로 {}개 저장, {}개 갱신했어요.",
                        r.fetched(), r.added(), r.updated());
            } catch (Exception e) {
                log.warn("TheCocktailDB 호출 실패 (DB에 있던 칵테일을 그대로 씀): {}", e.getMessage());
            }
        }
        if (cocktailRepository.count() == 0) {
            loadSample();
        }
    }

    /**
     * 새로고침: 기본 글자 + 관리자가 추가로 받아 둔 칵테일의 첫 글자를 모두 다시 받아 옴
     * → 지금 DB에 있는 API 칵테일이 전부 최신 내용으로 갱신됨
     */
    public ImportResult refresh() {
        Set<String> letters = new TreeSet<>(DEFAULT_LETTERS);
        for (CocktailEntity c : cocktailRepository.findBySource("API")) {
            String nameEn = c.getNameEn();
            if (nameEn != null && !nameEn.isBlank()) {
                String first = nameEn.substring(0, 1).toLowerCase();
                if (first.matches("[a-z0-9]")) letters.add(first);
            }
        }
        return importFromApi(List.copyOf(letters));
    }

    /** 글자별로 API를 불러 DB에 저장 (새 칵테일은 추가, 있던 칵테일은 갱신). 전부 실패하면 예외 (DB는 그대로) */
    public ImportResult importFromApi(List<String> letters) {
        List<Cocktail> fetched = new ArrayList<>();
        List<String> failed = new ArrayList<>();
        for (String letter : letters) {
            try {
                JsonNode body = restClient.get().uri("search.php?f={letter}", letter).retrieve().body(JsonNode.class);
                fetched.addAll(toCocktails(body));
            } catch (Exception e) {
                log.warn("TheCocktailDB '{}' 호출 실패: {}", letter, e.getMessage());
                failed.add(letter);
            }
        }
        if (failed.size() == letters.size()) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "TheCocktailDB에 연결하지 못했어요. 인터넷 연결을 확인하세요.");
        }
        CocktailWriter.SaveResult saved = writer.saveAll(fetched, "API");
        return new ImportResult(fetched.size(), saved.added(), saved.updated(), saved.removedSamples(), failed,
                cocktailRepository.count());
    }

    private void loadSample() {
        try (InputStream in = new ClassPathResource("data/cocktails-sample.json").getInputStream()) {
            CocktailWriter.SaveResult saved = writer.saveAll(toCocktails(objectMapper.readTree(in)), "SAMPLE");
            log.info("예시 칵테일 {}개를 DB에 저장했어요.", saved.added());
        } catch (IOException e) {
            throw new IllegalStateException("예시 칵테일 데이터를 읽지 못했어요.", e);
        }
    }

    /** 응답의 drinks 배열에서 알코올 칵테일만 변환 (결과가 없으면 drinks가 null로 옴) */
    private List<Cocktail> toCocktails(JsonNode body) {
        List<Cocktail> list = new ArrayList<>();
        if (body == null || !body.path("drinks").isArray()) return list;
        for (JsonNode d : body.path("drinks")) {
            if ("Alcoholic".equals(d.path("strAlcoholic").asText())) {
                list.add(mapper.fromApi(d));
            }
        }
        return list;
    }
}
