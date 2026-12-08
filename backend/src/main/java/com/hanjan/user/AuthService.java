package com.hanjan.user;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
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
    /** 관리자 가입 코드 (backend/.env 의 ADMIN_SIGNUP_CODE). 비어 있으면 관리자 가입을 막음 */
    private final String adminSignupCode;

    public AuthService(UserRepository userRepository, JwtProvider jwtProvider, AdminPolicy adminPolicy,
                       @Value("${app.admin.signup-code:}") String adminSignupCode) {
        this.userRepository = userRepository;
        this.jwtProvider = jwtProvider;
        this.adminPolicy = adminPolicy;
        this.adminSignupCode = adminSignupCode == null ? "" : adminSignupCode.trim();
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
        boolean admin = checkAdminCode(request.adminCode());
        User user = userRepository.save(new User(loginId, passwordEncoder.encode(request.password()), nickname, admin));
        return issue(user);
    }

    /**
     * 관리자 코드 확인. 비워 두면 일반 회원.
     * 입력했는데 틀리면 가입을 막음 (모르고 일반 회원으로 가입되는 일이 없게)
     */
    private boolean checkAdminCode(String code) {
        if (code == null || code.isBlank()) return false;
        if (adminSignupCode.isEmpty()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "관리자 코드로 가입할 수 없게 설정되어 있어요. 관리자 코드 칸을 비워 주세요.");
        }
        // 시간 차이로 코드를 알아내지 못하게 일정한 시간으로 비교
        boolean ok = MessageDigest.isEqual(code.trim().getBytes(StandardCharsets.UTF_8),
                adminSignupCode.getBytes(StandardCharsets.UTF_8));
        if (!ok) {
            throw new ApiException(HttpStatus.FORBIDDEN, "관리자 코드가 맞지 않아요.");
        }
        return true;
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
