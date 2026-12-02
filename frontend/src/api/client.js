import axios from "axios";

/** 브라우저 저장소 접근 (사생활 보호 모드 등에서 막혀도 화면이 죽지 않게) */
export const storage = {
  get(key, fallback = null) {
    try {
      const v = localStorage.getItem(key);
      return v === null ? fallback : JSON.parse(v);
    } catch {
      return fallback;
    }
  },
  set(key, value) {
    try {
      localStorage.setItem(key, JSON.stringify(value));
    } catch {
      /* 저장 실패는 무시 */
    }
  },
  remove(key) {
    try {
      localStorage.removeItem(key);
    } catch {
      /* 무시 */
    }
  },
};

/** 좋아요 중복 방지용 브라우저 ID (실서비스에서 좋아요를 회원 전용으로 바꾸면 필요 없음) */
function clientId() {
  let id = storage.get("clientId");
  if (!id) {
    id = (crypto.randomUUID && crypto.randomUUID()) || String(Date.now()) + Math.random().toString(16).slice(2);
    storage.set("clientId", id);
  }
  return id;
}

const api = axios.create({ baseURL: "/api" });

api.interceptors.request.use((config) => {
  const token = storage.get("token");
  if (token) config.headers.Authorization = `Bearer ${token}`;
  config.headers["X-Client-Id"] = clientId();
  return config;
});

/**
 * 로그인 토큰(JWT)이 만료됐거나 잘못되면 서버가 401을 줌 → 저장된 토큰을 지우고 화면에 로그아웃 상태를 알림
 * (토큰을 보내지 않은 요청의 401, 예를 들어 비밀번호가 틀린 로그인은 제외)
 */
api.interceptors.response.use(
  (res) => res,
  (error) => {
    if (error?.response?.status === 401 && error.config?.headers?.Authorization) {
      storage.remove("token");
      window.dispatchEvent(new Event("auth:expired"));
    }
    return Promise.reject(error);
  }
);

/** 서버가 보낸 {message}를 꺼내고, 서버가 꺼져 있으면 그 사실을 알려줌 */
export function errorMessage(error, fallback = "요청을 처리하지 못했어요.") {
  if (error?.response?.data?.message) return error.response.data.message;
  if (error?.response) return fallback;
  return "서버에 연결하지 못했어요. 백엔드(8080)가 켜져 있는지 확인하세요.";
}

export default api;
