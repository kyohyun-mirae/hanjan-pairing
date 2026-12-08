package com.hanjan.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 회원가입·로그인 요청과 응답 모음 */
public final class AuthDtos {

    private AuthDtos() {}

    public record SignupRequest(
            @NotBlank(message = "아이디를 입력하세요.")
            @Pattern(regexp = "^[a-zA-Z0-9_]{4,20}$", message = "아이디는 영문·숫자 4~20자로 입력하세요.")
            String loginId,
            @NotBlank(message = "비밀번호를 입력하세요.")
            @Size(min = 8, max = 30, message = "비밀번호는 8자 이상이어야 해요.")
            String password,
            @NotBlank(message = "닉네임을 입력하세요.")
            @Size(max = 12, message = "닉네임은 12자까지 쓸 수 있어요.")
            String nickname,
            /** 선택. 서버에 설정된 관리자 코드와 같으면 관리자로 가입 */
            @Size(max = 100, message = "관리자 코드가 너무 길어요.")
            String adminCode) {}

    public record LoginRequest(
            @NotBlank(message = "아이디를 입력하세요.") String loginId,
            @NotBlank(message = "비밀번호를 입력하세요.") String password) {}

    /** admin: 관리자면 true → 화면에 "관리자" 메뉴가 보임 */
    public record UserResponse(Long id, String loginId, String nickname, boolean admin) {}

    /** token: JWT, expiresIn: 유효 시간(초) — 지나면 다시 로그인 */
    public record AuthResponse(String token, long expiresIn, UserResponse user) {}
}
