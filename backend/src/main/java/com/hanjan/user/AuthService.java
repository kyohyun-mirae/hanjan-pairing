package com.hanjan.user;

import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.hanjan.common.AdminPolicy;
import com.hanjan.common.ApiException;
import com.hanjan.user.AuthDtos.AuthResponse;
import com.hanjan.user.AuthDtos.LoginRequest;
import com.hanjan.user.AuthDtos.SignupRequest;
import com.hanjan.user.AuthDtos.UserResponse;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final JwtProvider jwtProvider;
    private final AdminPolicy adminPolicy;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AuthService(UserRepository userRepository, JwtProvider jwtProvider, AdminPolicy adminPolicy) {
        this.userRepository = userRepository;
        this.jwtProvider = jwtProvider;
        this.adminPolicy = adminPolicy;
    }

    /** 화면에 보내는 회원 정보 (관리자 여부 포함) */
    public UserResponse toResponse(User user) {
        return new UserResponse(user.getId(), user.getLoginId(), user.getNickname(), adminPolicy.isAdmin(user));
    }

    public AuthResponse signup(SignupRequest request) {
        String loginId = request.loginId().trim();
        String nickname = request.nickname().trim();
        if (userRepository.existsByLoginId(loginId)) {
            throw new ApiException(HttpStatus.CONFLICT, "이미 쓰고 있는 아이디예요.");
        }
        if (userRepository.existsByNickname(nickname)) {
            throw new ApiException(HttpStatus.CONFLICT, "이미 쓰고 있는 닉네임이에요.");
        }
        User user = createUser(loginId, request.password(), nickname);
        return issue(user);
    }

    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByLoginId(request.loginId().trim())
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "아이디 또는 비밀번호가 맞지 않아요."));
        return issue(user);
    }

    /** 로그인·회원가입 응답: JWT + 유효 시간(초) + 회원 정보 */
    private AuthResponse issue(User user) {
        return new AuthResponse(jwtProvider.createToken(user.getId()), jwtProvider.getValiditySeconds(), toResponse(user));
    }

    /** Authorization: Bearer {JWT} → 회원. 토큰이 없거나 위조·만료면 빈 값 */
    public Optional<User> findByAuthorization(String authorizationHeader) {
        return jwtProvider.parseUserId(bearer(authorizationHeader)).flatMap(userRepository::findById);
    }

    /** 토큰을 보냈는지 (보냈는데 회원을 못 찾으면 = 만료·위조 → "다시 로그인" 안내에 사용) */
    public static boolean hasBearer(String authorizationHeader) {
        String token = bearer(authorizationHeader);
        return token != null && !token.isEmpty();
    }

    /** 시드 데이터와 회원가입에서 같이 쓰는 회원 생성 (비밀번호는 BCrypt로 저장) */
    public User createUser(String loginId, String rawPassword, String nickname) {
        return userRepository.save(new User(loginId, passwordEncoder.encode(rawPassword), nickname));
    }

    private static String bearer(String header) {
        if (header == null || !header.startsWith("Bearer ")) return null;
        return header.substring(7).trim();
    }
}
