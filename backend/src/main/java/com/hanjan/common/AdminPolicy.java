package com.hanjan.common;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.hanjan.user.User;

/**
 * 관리자 판별. 둘 중 하나면 관리자
 *  1) 회원가입 때 관리자 코드를 맞게 입력한 회원 (users.is_admin = true)
 *  2) application.yml의 app.admin.login-ids 에 적힌 아이디 (기본: dongdong, 시연용 계정)
 */
@Component
public class AdminPolicy {

    private final Set<String> adminLoginIds;

    public AdminPolicy(@Value("${app.admin.login-ids:dongdong}") String loginIds) {
        this.adminLoginIds = Arrays.stream(loginIds.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    public boolean isAdmin(User user) {
        return user != null && (user.isAdmin() || adminLoginIds.contains(user.getLoginId()));
    }

    /** 관리자가 아니면 403 */
    public void requireAdmin(User user) {
        if (!isAdmin(user)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "관리자만 할 수 있어요.");
        }
    }
}
