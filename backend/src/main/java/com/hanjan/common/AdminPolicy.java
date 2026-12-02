package com.hanjan.common;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.hanjan.user.User;

/**
 * 관리자 판별. application.yml의 app.admin.login-ids 에 적힌 아이디가 관리자 (기본: dongdong)
 * (회원이 많아지면 users 테이블에 role 컬럼을 두는 방식으로 바꾸면 됨)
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
        return user != null && adminLoginIds.contains(user.getLoginId());
    }

    /** 관리자가 아니면 403 */
    public void requireAdmin(User user) {
        if (!isAdmin(user)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "관리자만 할 수 있어요.");
        }
    }
}
