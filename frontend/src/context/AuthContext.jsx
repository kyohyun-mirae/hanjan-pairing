import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import * as api from "../api/index.js";
import { storage } from "../api/client.js";

const AuthContext = createContext(null);

/**
 * 로그인 상태 + 로그인/회원가입 창 열고 닫기.
 * 토큰(JWT, 1시간 유효)은 localStorage에 저장하고 axios 인터셉터가 Authorization 헤더로 붙인다.
 * 만료되면 client.js가 "auth:expired" 이벤트를 보내고, 여기서 로그아웃 상태로 바꾼다.
 */
export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [modal, setModal] = useState({ open: false, mode: "login" });

  // 새로고침해도 로그인 유지: 저장된 토큰으로 내 정보 확인
  useEffect(() => {
    if (!storage.get("token")) return;
    api
      .fetchMe()
      .then(setUser)
      .catch(() => storage.remove("token"));
  }, []);

  // 토큰 만료 → 로그아웃 상태로 (다시 로그인하면 됨)
  useEffect(() => {
    const onExpired = () => setUser(null);
    window.addEventListener("auth:expired", onExpired);
    return () => window.removeEventListener("auth:expired", onExpired);
  }, []);

  const saveSession = useCallback(({ token, user: u }) => {
    storage.set("token", token);
    setUser(u);
    setModal((m) => ({ ...m, open: false }));
  }, []);

  const value = useMemo(
    () => ({
      user,
      modal,
      openAuth: (mode = "login") => setModal({ open: true, mode }),
      closeAuth: () => setModal((m) => ({ ...m, open: false })),
      login: async (loginId, password) => saveSession(await api.login(loginId, password)),
      signup: async (loginId, password, nickname, adminCode) => saveSession(await api.signup(loginId, password, nickname, adminCode)),
      logout: async () => {
        try {
          await api.logout();
        } catch {
          /* JWT는 서버에 저장하지 않아서 토큰만 지우면 로그아웃. 서버가 꺼져 있어도 화면에서는 로그아웃 */
        }
        storage.remove("token");
        setUser(null);
      },
    }),
    [user, modal, saveSession]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  return useContext(AuthContext);
}
