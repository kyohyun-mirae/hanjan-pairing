package com.hanjan.user;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Optional;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * JWT 로그인 토큰 발급·검증 (HS256)
 *  - 토큰 안에 회원 번호(sub)와 만료 시간(exp)을 넣고 서버 비밀키로 서명
 *  - 서버는 서명만 확인하면 되므로 토큰을 DB에 저장하지 않음 (예전 login_token 테이블 대신)
 *  - 관리자 여부·닉네임은 토큰에 넣지 않고 매번 DB의 회원 정보로 확인 → 바뀌면 바로 반영
 * 비밀키: application.yml의 app.jwt.secret (backend/.env의 JWT_SECRET)
 */
@Component
public class JwtProvider {

    private final SecretKey key;
    private final long validityMillis;

    public JwtProvider(@Value("${app.jwt.secret}") String secret,
                       @Value("${app.jwt.validity-seconds:3600}") long validitySeconds) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            // HS256은 256비트(32바이트) 이상의 키가 필요
            throw new IllegalStateException("JWT_SECRET은 영문 32자 이상이어야 해요. (backend/.env)");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.validityMillis = validitySeconds * 1000;
    }

    public String createToken(Long userId) {
        Date now = new Date();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .issuedAt(now)
                .expiration(new Date(now.getTime() + validityMillis))
                .signWith(key)
                .compact();
    }

    /** 서명이 맞고 만료되지 않았으면 회원 번호, 아니면(위조·만료·형식 오류) 빈 값 */
    public Optional<Long> parseUserId(String token) {
        if (token == null || token.isBlank()) return Optional.empty();
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return Optional.of(Long.valueOf(claims.getSubject()));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public long getValiditySeconds() {
        return validityMillis / 1000;
    }
}
