import { useEffect, useState } from "react";
import Modal from "./Modal.jsx";
import { useAuth } from "../context/AuthContext.jsx";
import { errorMessage } from "../api/client.js";

export default function AuthModal() {
  const { modal, openAuth, closeAuth, login, signup } = useAuth();
  const [form, setForm] = useState({ loginId: "", password: "", nickname: "", adminCode: "" });
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const isLogin = modal.mode === "login";

  useEffect(() => {
    setForm({ loginId: "", password: "", nickname: "", adminCode: "" });
    setError("");
  }, [modal.open, modal.mode]);

  if (!modal.open) return null;

  const set = (key) => (e) => setForm((f) => ({ ...f, [key]: e.target.value }));

  const submit = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError("");
    try {
      if (isLogin) await login(form.loginId, form.password);
      else await signup(form.loginId, form.password, form.nickname, form.adminCode.trim());
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <Modal title={isLogin ? "로그인" : "회원가입"} onClose={closeAuth}>
      <form onSubmit={submit}>
        <label className="f" htmlFor="aId">아이디</label>
        <input id="aId" type="text" value={form.loginId} onChange={set("loginId")} maxLength={20} autoComplete="username" autoFocus />
        <label className="f" htmlFor="aPw">비밀번호{isLogin ? "" : " (8자 이상)"}</label>
        <input id="aPw" type="password" value={form.password} onChange={set("password")} maxLength={30}
               autoComplete={isLogin ? "current-password" : "new-password"} />
        {!isLogin && (
          <>
            <label className="f" htmlFor="aNick">닉네임</label>
            <input id="aNick" type="text" value={form.nickname} onChange={set("nickname")} maxLength={12} />
            <label className="f" htmlFor="aAdmin">관리자 코드 (선택)</label>
            <input id="aAdmin" type="password" value={form.adminCode} onChange={set("adminCode")} maxLength={100}
                   autoComplete="off" placeholder="관리자로 가입할 때만 입력" />
          </>
        )}
        <p className="err" role="alert">{error}</p>
        <div className="row between">
          <button className="btn ghost small" type="button" onClick={() => openAuth(isLogin ? "signup" : "login")}>
            {isLogin ? "회원가입" : "로그인으로"}
          </button>
          <div className="row">
            <button className="btn ghost" type="button" onClick={closeAuth}>취소</button>
            <button className="btn" type="submit" disabled={busy}>{isLogin ? "로그인" : "가입하기"}</button>
          </div>
        </div>
        {isLogin && <p className="note">테스트 계정: dongdong / password1 (관리자)</p>}
      </form>
    </Modal>
  );
}
