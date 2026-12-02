import { useEffect, useState } from "react";
import { Link, NavLink, useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext.jsx";
import { storage } from "../api/client.js";

const DOMAINS = [
  { path: "pairing", label: "한잔페어링" },
  { path: "cocktail", label: "칵테일" },
];

/** 왼쪽 위: 서비스 전환(한잔페어링 / 칵테일), 오른쪽 위: 탐색하기 / 게시판 / 더치페이 + 로그인 */
export default function Header() {
  const { pathname } = useLocation();
  const navigate = useNavigate();
  const { user, openAuth, logout } = useAuth();
  const current = pathname.replace("/", "");
  const isExplore = DOMAINS.some((d) => d.path === current);
  const [domain, setDomain] = useState(() => storage.get("domain", "pairing"));

  // 마지막으로 본 서비스를 기억해 두고 "탐색하기"가 그쪽으로 가게 함
  useEffect(() => {
    if (isExplore) {
      setDomain(current);
      storage.set("domain", current);
    }
  }, [current, isExplore]);

  return (
    <header className="top">
      <div className="wrap">
        <div className="brand" role="group" aria-label="서비스">
          {DOMAINS.map((d, i) => (
            <span key={d.path} style={{ display: "contents" }}>
              {i > 0 && <span className="slash" aria-hidden="true">/</span>}
              <button type="button" aria-current={domain === d.path} onClick={() => navigate(`/${d.path}`)}>
                {d.label}
              </button>
            </span>
          ))}
        </div>
        <nav className="menu" aria-label="메뉴">
          <Link to={`/${domain}`} aria-current={isExplore ? "page" : undefined}>탐색하기</Link>
          <NavLink to="/board">게시판</NavLink>
          <NavLink to="/dutch">더치페이</NavLink>
          {user?.admin && <NavLink to="/admin">관리자</NavLink>}
          <div className="auth">
            {user && <span className="who">{user.nickname} 님</span>}
            {user ? (
              <button className="btn small ghost" type="button" onClick={logout}>로그아웃</button>
            ) : (
              <button className="btn small" type="button" onClick={() => openAuth("login")}>로그인</button>
            )}
          </div>
        </nav>
      </div>
    </header>
  );
}
