import api from "./client.js";

/* 회원 */
export const signup = (loginId, password, nickname, adminCode) =>
  api.post("/auth/signup", { loginId, password, nickname, adminCode: adminCode || null }).then((r) => r.data);
export const login = (loginId, password) => api.post("/auth/login", { loginId, password }).then((r) => r.data);
export const fetchMe = () => api.get("/auth/me").then((r) => r.data);
export const logout = () => api.post("/auth/logout");

/* 술·안주 목록 (공공데이터를 합친 drinks.json / foods.json)
   fetchDrinks → { categories, drinks }, fetchFoods → { categories, foods } */
export const fetchDrinks = () => api.get("/drinks").then((r) => r.data);
export const fetchFoods = () => api.get("/foods").then((r) => r.data);
export const fetchDrinkProducts = (typeId) => api.get(`/drinks/${typeId}/products`).then((r) => r.data);

/* 페어링 추천: kind = DRINK | FOOD | COCKTAIL */
/* refresh: true면 저장된 결과 대신 AI에게 다시 추천받음 */
export const recommendPairing = (kind, subject, refresh = false) =>
  api.post("/pairings/recommend", { kind, subject, refresh }).then((r) => r.data);
export const toggleLike = (pairKey) => api.post("/pairings/likes", { pairKey }).then((r) => r.data);
/* AI 질문 기록: 이 항목에 대해 AI가 예전에 답한 것들 (다시 추천으로 바뀐 결과 포함) */
export const fetchPairingHistory = (kind, subject) =>
  api.get("/pairings/history", { params: { kind, subject } }).then((r) => r.data);
export const fetchRanking = () => api.get("/pairings/ranking").then((r) => r.data);

/* 칵테일 (TheCocktailDB에서 받아 서버 DB에 저장된 것) */
export const fetchCocktails = () => api.get("/cocktails").then((r) => r.data);

/* 게시판 */
/* 게시글 목록(페이징): page는 0부터 → { content, page, size, totalElements, totalPages, last } */
export const fetchPosts = (filter, page = 0, size) =>
  api.get("/posts", { params: { filter, page, ...(size ? { size } : {}) } }).then((r) => r.data);
export const fetchPost = (id) => api.get(`/posts/${id}`).then((r) => r.data);
export const createPost = (title, content) => api.post("/posts", { title, content }).then((r) => r.data);
export const deletePost = (id) => api.delete(`/posts/${id}`);
export const addComment = (id, content) => api.post(`/posts/${id}/comments`, { content }).then((r) => r.data);
export const votePost = (id, type) => api.post(`/posts/${id}/votes`, { type }).then((r) => r.data);

/* 더치페이 계산 */
export const calculateSettlement = (payload) => api.post("/settlements/calculate", payload).then((r) => r.data);
export const deleteComment = (postId, commentId) => api.delete(`/posts/${postId}/comments/${commentId}`).then((r) => r.data);

/* 관리자 (dongdong) */
export const fetchAdminPrompt = () => api.get("/admin/prompt").then((r) => r.data);
export const updateAdminPrompt = (systemPrompt, userTemplate, clearCache) =>
  api.put("/admin/prompt", { systemPrompt, userTemplate, clearCache }).then((r) => r.data);
export const resetAdminPrompt = () => api.post("/admin/prompt/reset").then((r) => r.data);
export const testAdminPrompt = (payload) => api.post("/admin/prompt/test", payload).then((r) => r.data);
export const fetchAdminPairings = () => api.get("/admin/pairings").then((r) => r.data);
/* params 없음: 전부, { kind }: 종류 전부, { kind, subject }: 항목 하나 */
export const clearAdminPairings = (params = {}) => api.delete("/admin/pairings", { params }).then((r) => r.data);
/* 관리자 - 칵테일: TheCocktailDB에서 받아 DB에 저장
   refresh: 지금 있는 칵테일을 다시 받아 최신으로 갱신 / import: 첫 글자를 골라 더 받기 (letters: "a,b,c") */
export const fetchAdminCocktailStatus = () => api.get("/admin/cocktails/status").then((r) => r.data);
export const refreshAdminCocktails = () => api.post("/admin/cocktails/refresh").then((r) => r.data);
export const importAdminCocktails = (letters) =>
  api.post("/admin/cocktails/import", null, { params: letters ? { letters } : {} }).then((r) => r.data);
