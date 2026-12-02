package com.hanjan.pairing;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 기본 조합(시드). AI 키가 없어도 대표 조합은 바로 보이도록 넣어 둔 초기 데이터.
 * resources/data/seed-pairings.json — 키는 "DRINK:희석식 소주" 형식, 이름은 반드시 목록에 있는 것만
 * [DB] 실서비스에서는 data.sql 또는 초기화 스크립트로 pairing 테이블에 source='SEED'로 넣어 두면 이 클래스는 필요 없음
 */
@Component
public class SeedPairings {

    private final Map<String, List<PairingItem>> seeds;

    public SeedPairings(ObjectMapper objectMapper) {
        try (InputStream in = new ClassPathResource("data/seed-pairings.json").getInputStream()) {
            this.seeds = Map.copyOf(objectMapper.readValue(in, new TypeReference<Map<String, List<PairingItem>>>() {}));
        } catch (IOException e) {
            throw new UncheckedIOException("seed-pairings.json 파일을 읽지 못했어요.", e);
        }
    }

    public Optional<List<PairingItem>> find(PairingKind kind, String subject) {
        return Optional.ofNullable(seeds.get(kind + ":" + subject));
    }
}
