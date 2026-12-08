import { useCallback, useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import { useAuth } from "../context/AuthContext.jsx";
import Pagination from "../components/Pagination.jsx";
import * as api from "../api/index.js";
import { errorMessage } from "../api/client.js";
import { shortDate } from "../utils/format.js";

const TABS = [
  { value: "prompt", label: "AI 프롬프트" },
  { value: "pairings", label: "저장된 추천" },
  { value: "posts", label: "게시물 관리" },
  { value: "cocktails", label: "칵테일 데이터" },
];

const KIND_LABEL = { DRINK: "술 → 안주", FOOD: "안주 → 술", COCKTAIL: "칵테일 → 안주" };

/** 관리자 화면 (app.admin.login-ids, 기본 dongdong). 서버에서도 관리자가 아니면 403으로 막음 */
export default function AdminPage() {
  const { user, openAuth } = useAuth();
  const [tab, setTab] = useState("prompt");

  if (!user) {
    return (
      <section>
        <h1>관리자</h1>
        <div className="notice">
          <span>관리자 계정으로 로그인해야 볼 수 있어요.</span>
          <button className="btn small" type="button" onClick={() => openAuth("login")}>로그인</button>
        </div>
      </section>
    );
  }
  if (!user.admin) {
    return (
      <section>
        <h1>관리자</h1>
        <p className="lead">관리자만 볼 수 있는 화면이에요. <Link to="/pairing">탐색하기로 돌아가기</Link></p>
      </section>
    );
  }

  return (
    <section className="admin">
      <h1>관리자</h1>
      <p className="lead">AI 추천에 쓰는 프롬프트를 고치고, 저장된 추천·게시물·칵테일 데이터를 관리해요.</p>
      <div className="seg admin-tabs" role="tablist" aria-label="관리 메뉴">
        {TABS.map((t) => (
          <button key={t.value} type="button" role="tab" aria-selected={tab === t.value} aria-pressed={tab === t.value}
                  onClick={() => setTab(t.value)}>
            {t.label}
          </button>
        ))}
      </div>
      {tab === "prompt" && <PromptTab />}
      {tab === "pairings" && <PairingsTab />}
      {tab === "posts" && <PostsTab />}
      {tab === "cocktails" && <CocktailsTab />}
    </section>
  );
}

/* ------------------------------------------------------------------ */
/* AI 프롬프트                                                          */
/* ------------------------------------------------------------------ */

function PromptTab() {
  const [saved, setSaved] = useState(null);
  const [draft, setDraft] = useState({ systemPrompt: "", userTemplate: "" });
  const [clearCache, setClearCache] = useState(true);
  const [msg, setMsg] = useState({ ok: "", err: "" });
  const [busy, setBusy] = useState("");
  const [confirmReset, setConfirmReset] = useState(false);

  const load = useCallback(() => {
    api.fetchAdminPrompt()
      .then((p) => {
        setSaved(p);
        setDraft({ systemPrompt: p.systemPrompt, userTemplate: p.userTemplate });
      })
      .catch((e) => setMsg({ ok: "", err: errorMessage(e, "프롬프트를 불러오지 못했어요.") }));
  }, []);
  useEffect(load, [load]);

  const dirty = saved && (draft.systemPrompt !== saved.systemPrompt || draft.userTemplate !== saved.userTemplate);

  const save = async () => {
    setBusy("save");
    setMsg({ ok: "", err: "" });
    try {
      const p = await api.updateAdminPrompt(draft.systemPrompt, draft.userTemplate, clearCache);
      setSaved(p);
      setDraft({ systemPrompt: p.systemPrompt, userTemplate: p.userTemplate });
      setMsg({ ok: clearCache ? "저장했어요. 저장된 추천도 비워서 다음 추천부터 새 프롬프트가 쓰여요." : "저장했어요. 새로 고르는 항목부터 새 프롬프트가 쓰여요.", err: "" });
    } catch (e) {
      setMsg({ ok: "", err: errorMessage(e) });
    } finally {
      setBusy("");
    }
  };

  const reset = async () => {
    setBusy("reset");
    setConfirmReset(false);
    try {
      const p = await api.resetAdminPrompt();
      setSaved(p);
      setDraft({ systemPrompt: p.systemPrompt, userTemplate: p.userTemplate });
      setMsg({ ok: "기본 프롬프트로 되돌렸어요.", err: "" });
    } catch (e) {
      setMsg({ ok: "", err: errorMessage(e) });
    } finally {
      setBusy("");
    }
  };

  if (!saved) {
    return <div className="panel">{msg.err ? <p className="err">{msg.err}</p> : <p className="muted">불러오는 중이에요…</p>}</div>;
  }

  return (
    <div className="admin-grid">
      <div className="panel" style={{ display: "grid", gap: 12 }}>
        <div className="row between">
          <h3>프롬프트 편집</h3>
          <span className={`status-pill ${saved.aiReady ? "on" : "off"}`}>
            {saved.aiReady ? `GPT 연결됨 · ${saved.model}` : "AI 키 없음"}
          </span>
        </div>
        {!saved.aiReady && (
          <p className="notice-text" style={{ margin: 0 }}>
            <code>backend/.env</code>의 <code>OPENAI_API_KEY</code>에 키를 넣고 백엔드를 다시 켜면 AI 추천과 테스트를 쓸 수 있어요.
          </p>
        )}
        <p className="muted" style={{ margin: 0, fontSize: ".9rem" }}>
          {saved.isDefault ? "지금은 기본 프롬프트를 쓰고 있어요." : `${saved.updatedBy || "관리자"}가 ${shortDate(saved.updatedAt)}에 수정한 프롬프트예요.`}
        </p>

        <div>
          <label className="f" htmlFor="sysPrompt" style={{ marginTop: 0 }}>시스템 프롬프트 (AI의 역할과 말투)</label>
          <textarea id="sysPrompt" className="prompt-area" value={draft.systemPrompt} maxLength={2000}
                    onChange={(e) => setDraft((d) => ({ ...d, systemPrompt: e.target.value }))} />
        </div>
        <div>
          <label className="f" htmlFor="userTpl" style={{ marginTop: 0 }}>질문 템플릿 (매번 보내는 질문)</label>
          <textarea id="userTpl" className="prompt-area tall" value={draft.userTemplate} maxLength={4000}
                    onChange={(e) => setDraft((d) => ({ ...d, userTemplate: e.target.value }))} />
          <ul className="placeholder-list">
            <li><code>{"{question}"}</code> → 술 "소주"에 어울리는 안주</li>
            <li><code>{"{subject}"}</code> → 소주</li>
            <li><code>{"{candidates}"}</code> → 고를 수 있는 이름 목록 (꼭 넣어야 해요)</li>
            <li>응답 형식(JSON) 안내는 서버가 항상 맨 뒤에 붙여요.</li>
          </ul>
        </div>

        <label className="row" style={{ gap: 8, fontSize: ".92rem" }}>
          <input type="checkbox" checked={clearCache} onChange={(e) => setClearCache(e.target.checked)} />
          저장하면서 저장된 추천도 비우기 (새 프롬프트로 다시 추천받기)
        </label>

        <div className="row">
          <button className="btn" type="button" onClick={save} disabled={!dirty || busy !== ""}>
            {busy === "save" ? "저장하는 중…" : "저장"}
          </button>
          <button className="btn ghost" type="button" disabled={!dirty || busy !== ""}
                  onClick={() => setDraft({ systemPrompt: saved.systemPrompt, userTemplate: saved.userTemplate })}>
            고친 내용 버리기
          </button>
          {!saved.isDefault && !confirmReset && (
            <button className="btn ghost" type="button" onClick={() => setConfirmReset(true)} disabled={busy !== ""}>
              기본값으로 되돌리기
            </button>
          )}
        </div>
        {confirmReset && (
          <div className="confirm">
            <span>수정한 프롬프트를 지우고 기본 프롬프트로 되돌릴까요?</span>
            <button className="btn small" type="button" onClick={reset}>되돌리기</button>
            <button className="btn ghost small" type="button" onClick={() => setConfirmReset(false)}>취소</button>
          </div>
        )}
        {msg.ok && <p className="ok-text" role="status">{msg.ok}</p>}
        {msg.err && <p className="err" role="alert">{msg.err}</p>}
      </div>

      <PromptTester draft={draft} aiReady={saved.aiReady} />
    </div>
  );
}

/** 저장하기 전에 지금 고친 프롬프트로 AI를 불러 결과를 미리 보기 (추천 결과는 저장 안 함) */
function PromptTester({ draft, aiReady }) {
  const [kind, setKind] = useState("DRINK");
  const [subject, setSubject] = useState("소주");
  const [options, setOptions] = useState({ DRINK: [], FOOD: [], COCKTAIL: [] });
  const [state, setState] = useState({ status: "idle" });

  useEffect(() => {
    Promise.allSettled([api.fetchDrinks(), api.fetchFoods(), api.fetchCocktails()]).then(([d, f, c]) => {
      setOptions({
        DRINK: d.status === "fulfilled" ? d.value.drinks.map((x) => x.name) : [],
        FOOD: f.status === "fulfilled" ? f.value.foods.map((x) => x.name) : [],
        COCKTAIL: c.status === "fulfilled" ? c.value.cocktails.map((x) => x.name) : [],
      });
    });
  }, []);

  const changeKind = (k) => {
    setKind(k);
    setSubject(k === "DRINK" ? "소주" : k === "FOOD" ? "삼겹살구이" : "모히토");
    setState({ status: "idle" });
  };

  const run = async () => {
    setState({ status: "loading" });
    try {
      const r = await api.testAdminPrompt({ kind, subject: subject.trim(), ...draft });
      setState({ status: "done", result: r });
    } catch (e) {
      setState({ status: "error", message: errorMessage(e, "테스트하지 못했어요.") });
    }
  };

  return (
    <div className="panel" style={{ display: "grid", gap: 12 }}>
      <h3>미리 테스트</h3>
      <p className="muted" style={{ margin: 0, fontSize: ".9rem" }}>
        왼쪽에서 고친 내용(저장 전)으로 AI를 불러 봐요. 결과는 저장되지 않아요.
      </p>
      <div className="seg" role="group" aria-label="테스트 종류" style={{ width: "100%", display: "grid", gridTemplateColumns: "repeat(3, 1fr)" }}>
        {Object.entries(KIND_LABEL).map(([k, label]) => (
          <button key={k} type="button" aria-pressed={kind === k} onClick={() => changeKind(k)}>{label}</button>
        ))}
      </div>
      <div>
        <label className="f" htmlFor="testSubject" style={{ marginTop: 0 }}>테스트할 항목</label>
        <input id="testSubject" type="text" list="testSubjectList" value={subject} onChange={(e) => setSubject(e.target.value)} />
        <datalist id="testSubjectList">
          {options[kind].map((n) => <option key={n} value={n} />)}
        </datalist>
      </div>
      <button className="btn" type="button" onClick={run} disabled={!aiReady || state.status === "loading" || !subject.trim()}>
        {state.status === "loading" ? "AI가 고르는 중…" : "이 프롬프트로 테스트"}
      </button>
      {!aiReady && <p className="muted" style={{ margin: 0, fontSize: ".88rem" }}>AI 키가 있어야 테스트할 수 있어요.</p>}

      {state.status === "error" && <p className="err">{state.message}</p>}
      {state.status === "done" && (
        <div>
          {state.result.items.length === 0 ? (
            <p className="notice-text">AI가 목록 안에서 고른 결과가 없어요. 아래 원문을 보고 프롬프트를 고쳐 보세요.</p>
          ) : (
            <ul className="result-list">
              {state.result.items.map((i) => (
                <li key={i.name}><div><strong>{i.name}</strong><p>{i.reason}</p></div></li>
              ))}
            </ul>
          )}
          <details className="raw">
            <summary>AI가 보낸 원문 ({state.result.model})</summary>
            <pre>{state.result.rawResponse || "(빈 응답)"}</pre>
          </details>
          <details className="raw">
            <summary>실제로 보낸 질문 (후보 목록 포함)</summary>
            <pre>{state.result.userPrompt}</pre>
          </details>
        </div>
      )}
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* 저장된 추천                                                          */
/* ------------------------------------------------------------------ */

function PairingsTab() {
  const [data, setData] = useState(null);
  const [error, setError] = useState("");
  const [msg, setMsg] = useState("");
  const [confirm, setConfirm] = useState(null);   // { label, params }

  const load = useCallback(() => {
    api.fetchAdminPairings().then(setData).catch((e) => setError(errorMessage(e, "추천 목록을 불러오지 못했어요.")));
  }, []);
  useEffect(load, [load]);

  // 최근 목록을 항목(종류 + 고른 것) 단위로 묶음
  const groups = useMemo(() => {
    if (!data) return [];
    const map = new Map();
    data.recent.forEach((r) => {
      const key = `${r.kind}|${r.subject}`;
      if (!map.has(key)) map.set(key, { kind: r.kind, subject: r.subject, source: r.source, createdAt: r.createdAt, items: [] });
      map.get(key).items.push(r);
    });
    return [...map.values()];
  }, [data]);

  const clear = async (params) => {
    setConfirm(null);
    try {
      const r = await api.clearAdminPairings(params);
      setMsg(`${r.deleted}개를 지웠어요. 다음에 고를 때 AI가 다시 추천해요.`);
      load();
    } catch (e) {
      setError(errorMessage(e));
    }
  };

  if (!data) return <div className="panel">{error ? <p className="err">{error}</p> : <p className="muted">불러오는 중이에요…</p>}</div>;

  return (
    <div className="panel">
      <div className="row between">
        <h3>저장된 추천</h3>
        <button className="btn ghost small" type="button" onClick={load}>새로고침</button>
      </div>
      <p className="muted" style={{ margin: "6px 0 0", fontSize: ".9rem" }}>
        한 번 AI가 추천한 조합은 저장해 두고 다시 쓰기 때문에, 프롬프트를 바꿨다면 여기서 비워야 새 프롬프트로 추천돼요.
      </p>
      <dl className="stat-row">
        <div className="stat"><dt>전체</dt><dd>{data.total}</dd></div>
        <div className="stat"><dt>AI 추천</dt><dd>{data.ai}</dd></div>
        <div className="stat"><dt>기본 조합</dt><dd>{data.seed}</dd></div>
        {Object.entries(KIND_LABEL).map(([k, label]) => (
          <div className="stat" key={k}><dt>{label}</dt><dd>{data.byKind?.[k] ?? 0}</dd></div>
        ))}
      </dl>

      <div className="row">
        <button className="btn ghost small" type="button" onClick={() => setConfirm({ label: "저장된 추천 전부", params: {} })}>전부 비우기</button>
        {Object.entries(KIND_LABEL).map(([k, label]) => (
          <button key={k} className="btn ghost small" type="button" onClick={() => setConfirm({ label: `${label} 추천 전부`, params: { kind: k } })}>
            {label}만 비우기
          </button>
        ))}
      </div>
      {confirm && (
        <div className="confirm" style={{ marginTop: 10 }}>
          <span>{confirm.label}를 지울까요? 지운 항목은 다음에 고를 때 AI가 다시 추천해요.</span>
          <button className="btn small" type="button" onClick={() => clear(confirm.params)}>지우기</button>
          <button className="btn ghost small" type="button" onClick={() => setConfirm(null)}>취소</button>
        </div>
      )}
      {msg && <p className="ok-text" role="status">{msg}</p>}
      {error && <p className="err">{error}</p>}

      <h3 style={{ marginTop: 18 }}>최근 저장된 항목</h3>
      {groups.length === 0 ? (
        <p className="muted">아직 저장된 추천이 없어요.</p>
      ) : (
        <div className="table-wrap" style={{ marginTop: 8 }}>
          <table>
            <thead>
              <tr><th style={{ width: 110 }}>종류</th><th style={{ width: 130 }}>고른 것</th><th>추천</th><th style={{ width: 80 }}>출처</th><th style={{ width: 90 }}></th></tr>
            </thead>
            <tbody>
              {groups.map((g) => (
                <tr key={`${g.kind}|${g.subject}`}>
                  <td><span className="kind-badge">{KIND_LABEL[g.kind]}</span></td>
                  <td><b>{g.subject}</b></td>
                  <td>{g.items.map((i) => i.item).join(", ")}</td>
                  <td className={g.source === "AI" ? "" : "muted"}>{g.source === "AI" ? "AI" : "기본"}</td>
                  <td>
                    <button className="btn ghost small" type="button" onClick={() => clear({ kind: g.kind, subject: g.subject })}>
                      다시 추천
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* 게시물 관리                                                          */
/* ------------------------------------------------------------------ */

function PostsTab() {
  const [page, setPage] = useState(0);
  const [data, setData] = useState(null);   // { content, totalElements, totalPages }
  const [error, setError] = useState("");
  const [msg, setMsg] = useState("");
  const [confirmId, setConfirmId] = useState(null);

  const load = useCallback(() => {
    api.fetchPosts("all", page, 20)
      .then((d) => {
        if (d.content.length === 0 && page > 0) setPage(Math.max(0, d.totalPages - 1));   // 마지막 글을 지워 페이지가 비면 앞으로
        else setData(d);
      })
      .catch((e) => setError(errorMessage(e, "글 목록을 불러오지 못했어요.")));
  }, [page]);
  useEffect(load, [load]);

  const remove = async (post) => {
    setConfirmId(null);
    try {
      await api.deletePost(post.id);
      setMsg(`"${post.title}" 글을 지웠어요.`);
      load();
    } catch (e) {
      setError(errorMessage(e));
    }
  };

  if (!data) return <div className="panel">{error ? <p className="err">{error}</p> : <p className="muted">불러오는 중이에요…</p>}</div>;

  return (
    <div className="panel">
      <div className="row between">
        <h3>전체 게시물 {data.totalElements}개</h3>
        <button className="btn ghost small" type="button" onClick={load}>새로고침</button>
      </div>
      <p className="muted" style={{ margin: "6px 0 12px", fontSize: ".9rem" }}>
        글을 지우면 댓글과 추천 기록도 같이 지워져요. 댓글만 지우려면 <Link to="/board">게시판</Link>에서 글을 열고 댓글 옆 삭제를 누르세요.
      </p>
      {msg && <p className="ok-text" role="status">{msg}</p>}
      {error && <p className="err">{error}</p>}
      <div className="table-wrap">
        <table>
          <thead>
            <tr><th style={{ width: 56 }}>번호</th><th>제목</th><th style={{ width: 110 }}>글쓴이</th><th style={{ width: 56 }}>추천</th><th style={{ width: 56 }}>댓글</th><th style={{ width: 70 }}>날짜</th><th style={{ width: 150 }}></th></tr>
          </thead>
          <tbody>
            {data.content.length === 0 && <tr><td colSpan={7} className="muted">글이 없어요.</td></tr>}
            {data.content.map((p) => (
              <tr key={p.id}>
                <td className="num">{p.id}</td>
                <td>{p.best && <span className="best">개념</span>}{p.title}</td>
                <td>{p.author}</td>
                <td className="num">{p.up}</td>
                <td className="num">{p.commentCount}</td>
                <td className="num">{shortDate(p.createdAt)}</td>
                <td>
                  {confirmId === p.id ? (
                    <span className="row" style={{ gap: 6 }}>
                      <button className="btn small" type="button" onClick={() => remove(p)}>삭제</button>
                      <button className="btn ghost small" type="button" onClick={() => setConfirmId(null)}>취소</button>
                    </span>
                  ) : (
                    <button className="btn ghost small" type="button" onClick={() => setConfirmId(p.id)}>삭제</button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <Pagination page={page} totalPages={data.totalPages} onChange={setPage} />
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* 칵테일 데이터: TheCocktailDB API → DB(cocktail, ingredient, cocktail_ingredient) */
/* ------------------------------------------------------------------ */
function CocktailsTab() {
  const [data, setData] = useState(null);
  const [letters, setLetters] = useState("");
  const [busy, setBusy] = useState(false);
  const [msg, setMsg] = useState({ ok: "", err: "" });

  const load = useCallback(() => {
    api.fetchAdminCocktailStatus().then(setData).catch((e) => setMsg({ ok: "", err: errorMessage(e, "칵테일 현황을 불러오지 못했어요.") }));
  }, []);
  useEffect(load, [load]);

  /** 받아 온 결과를 한 문장으로 */
  const resultText = (r) => {
    const parts = [`API에서 ${r.fetched}개를 받아 ${r.added}개를 새로 저장하고 ${r.updated}개를 최신 내용으로 갱신했어요`];
    if (r.removedSamples) parts.push(`예시 칵테일 ${r.removedSamples}개는 진짜 데이터로 바꿨어요`);
    if (r.failedLetters?.length) parts.push(`'${r.failedLetters.join(", ")}' 글자는 받지 못했어요`);
    return parts.join(". ") + ".";
  };

  const run = async (request) => {
    setBusy(true);
    setMsg({ ok: "", err: "" });
    try {
      setMsg({ ok: resultText(await request()), err: "" });
      load();
    } catch (e) {
      setMsg({ ok: "", err: errorMessage(e, "칵테일을 받아 오지 못했어요.") });
    } finally {
      setBusy(false);
    }
  };
  const runRefresh = () => run(() => api.refreshAdminCocktails());
  const runImport = () => run(() => api.importAdminCocktails(letters.trim()));

  const st = data?.status;
  return (
    <div className="panel">
      <h3>칵테일 데이터 (TheCocktailDB)</h3>
      <p className="muted" style={{ marginTop: 4 }}>
        서버를 켤 때마다 API에서 받아 DB를 최신으로 맞추고, 화면은 DB에서 바로 읽어요. 새로고침을 누르면 지금 바로 다시 받아 와요.
      </p>
      {st && (
        <dl className="stat-row">
          <div className="stat"><dt>저장된 칵테일</dt><dd>{st.total}</dd></div>
          <div className="stat"><dt>API로 받은 것</dt><dd>{st.apiCount}</dd></div>
          <div className="stat"><dt>예시 데이터</dt><dd>{st.sampleCount}</dd></div>
          <div className="stat"><dt>재료</dt><dd>{st.ingredientCount}</dd></div>
        </dl>
      )}
      <div className="row">
        <button className="btn" type="button" onClick={runRefresh} disabled={busy}>
          {busy ? "받아 오는 중…" : "새로고침 (API에서 다시 받기)"}
        </button>
      </div>
      <p className="note">지금 DB에 있는 칵테일을 모두 다시 받아 이름·조리법·재료를 최신 내용으로 바꾸고, 새로 생긴 칵테일은 추가해요.</p>
      <label className="f" htmlFor="cocktailLetters">더 받아 올 첫 글자 (쉼표로 구분, 비우면 기본 글자)</label>
      <div className="row">
        <input id="cocktailLetters" type="text" value={letters} onChange={(e) => setLetters(e.target.value)}
               placeholder={data ? data.defaultLetters.join(",") : "a,b,c"} style={{ flex: 1, minWidth: 160 }} />
        <button className="btn" type="button" onClick={runImport} disabled={busy}>
          {busy ? "받아 오는 중…" : "이 글자로 더 받기"}
        </button>
      </div>
      <p className="note">이미 저장된 칵테일은 최신 내용으로 갱신돼요. 예시 데이터만 있을 때 받아 오면 예시는 지우고 진짜 데이터로 바꿔요.</p>
      {msg.ok && <p className="ok-text" role="status">{msg.ok}</p>}
      {msg.err && <p className="err" role="alert">{msg.err}</p>}
    </div>
  );
}
