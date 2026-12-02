package com.hanjan.user;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.hanjan.user.AuthDtos.AuthResponse;
import com.hanjan.user.AuthDtos.LoginRequest;
import com.hanjan.user.AuthDtos.SignupRequest;
import com.hanjan.user.AuthDtos.UserResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/signup")
    public AuthResponse signup(@Valid @RequestBody SignupRequest request) {
        return authService.signup(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/me")
    public UserResponse me(@CurrentUser User user) {
        return authService.toResponse(user);
    }

    /**
     * JWT는 서버에 저장하지 않으므로 로그아웃은 브라우저가 토큰을 지우는 것으로 끝남 (서버는 할 일 없음).
     * 토큰은 만료 시간(1시간)까지는 유효함. 즉시 막아야 하면 로그아웃한 토큰을 블랙리스트 테이블에 저장하는 방식으로 확장
     */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent().build();
    }
}
