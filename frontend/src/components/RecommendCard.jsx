import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { fetchPairingHistory, recommendPairing, toggleLike } from "../api/index.js";
import { errorMessage } from "../api/client.js";

const SOURCE_LABEL = {
  AI: "방금 AI가 추천",
  CACHE: "저장된 AI 추천",
  SEED: "기본 조합",
};

/**
 * 오른쪽 추천 결과. subject가 바뀔 때마다 서버에 추천을 요청한다.
 * 서버가 저장된 AI 결과 → GPT 호출 → (실패 시) 기본 조합 순서로 처리하므로 처음 고른 조합만 몇 초 걸린다.
 *  kind: DRINK(술 → 안주) | FOOD(안주 → 술) | COCKTAIL(칵테일 → 안주)
 */
/** AI 추천 한 줄 → 게시글 초안 (등록은 하지 않고 글쓰기 창에 채우기만 함) */
function toDraft(item) {
  const [left, right] = item.pairKey.split("|");
  return {
    title: `${left} + ${right} 조합`.slice(0, 60),
    content: [
      `${left}에 ${right}, AI가 추천해 준 조합이에요.`,
      "",
      `AI 추천 이유: ${item.reason}`,
      "",
      "직접 먹어 본 후기를 적어 주세요.",
      "- 어울렸던 점: ",
      "- 아쉬웠던 점: ",
    ].join("\n"),
  };
}

export default function RecommendCard({ kind, subject, placeholder, onLikeChange }) {
  const [state, setState] = useState({ status: "idle" });
  const navigate = useNavigate();

  useEffect(() => {
    if (!subject) {
      setState({ status: "idle" });
      return;
    }
    let cancelled = false;
    setState({ status: "loading" });
    recommendPairing(kind, subject)
      .then((data) => !cancelled && setState({ status: "done", data }))
      .catch((e) => !cancelled && setState({ status: "error", message: errorMessage(e, "추천을 가져오지 못했어요.") }));
    return () => {
      cancelled = true;
    };
  }, [kind, subject]);

  /** 다시 추천: 실패해도 지금 보이는 추천은 그대로 두고 오류만 보여줌 */
  const refresh = async () => {
    setState((s) => ({ ...s, refreshing: true, refreshError: "" }));
    try {
      const data = await recommendPairing(kind, subject, true);
      // 기다리는 사이 다른 항목을 골랐으면 그 결과를 덮어쓰지 않음
      setState((s) => (s.data?.subject === data.subject ? { status: "done", data } : s));
    } catch (e) {
      setState((s) => ({ ...s, refreshing: false, refreshError: errorMessage(e, "다시 추천받지 못했어요.") }));
    }
  };

  const like = async (item) => {
    try {
      const res = await toggleLike(item.pairKey);
      setState((s) => ({
        ...s,
        data: { ...s.data, items: s.data.items.map((i) => (i.pairKey === res.pairKey ? { ...i, likes: res.likes, liked: res.liked } : i)) },
      }));
      onLikeChange?.();
    } catch (e) {
      setState((s) => ({ ...s, likeError: errorMessage(e) }));
    }
  };

  if (state.status === "idle") return <div className="panel"><p className="muted" style={{ margin: 0 }}>{placeholder}</p></div>;
  if (state.status === "loading") return <div className="panel"><p className="thinking">AI가 추천을 고르는 중이에요… 처음 고른 항목은 몇 초 걸릴 수 있어요.</p></div>;
  if (state.status === "error") {
    return (
      <div className="panel">
        <p className="err" style={{ margin: 0 }}>{state.message}</p>
        <AiHistory kind={kind} subject={subject} reloadKey="error" onWrite={(i) => navigate("/board", { state: { draft: toDraft(i) } })} />
      </div>
    );
  }

  const { data } = state;
  return (
    <div className="panel">
      <div className="row between">
        <h3>{data.subject}{kind === "FOOD" ? "에 어울리는 술" : "에 어울리는 안주"}</h3>
        <span className={`source${data.source === "SEED" ? " warn" : ""}`}>{SOURCE_LABEL[data.source] || data.source}</span>
      </div>
      {data.notice && <p className="notice-text">{data.notice}</p>}
      <ul className={`result-list${state.refreshing ? " fading" : ""}`}>
        {data.items.map((i) => (
          <li key={i.pairKey}>
            <div>
              <strong>{i.name}</strong>
              <p>{i.reason}</p>
            </div>
            <div className="item-actions">
              <button className="like" type="button" aria-pressed={i.liked} onClick={() => like(i)} aria-label={`${i.name} 좋아요`}>
                ♥ {i.likes}
              </button>
              {/* 게시판 글쓰기 창을 이 추천으로 채워서 열기만 함 (등록은 사용자가 직접) */}
              <button className="write-btn" type="button" onClick={() => navigate("/board", { state: { draft: toDraft(i) } })}>
                ✎ 글로 쓰기
              </button>
            </div>
          </li>
        ))}
      </ul>
      {state.likeError && <p className="err">{state.likeError}</p>}
      <div className="refresh-row">
        <button className="btn ghost small" type="button" onClick={refresh} disabled={state.refreshing}>
          {state.refreshing ? "AI가 다른 조합을 고르는 중…" : "↻ AI에게 다시 추천받기"}
        </button>
        <span className="muted">지금 추천과 겹치지 않는 조합으로 바꿔요</span>
      </div>
      {state.refreshError && <p className="err" role="alert">{state.refreshError}</p>}
      <AiHistory kind={kind} subject={data.subject} reloadKey={data.items.map((i) => i.name).join("|")}
                 onWrite={(i) => navigate("/board", { state: { draft: toDraft(i) } })} />
    </div>
  );
}

/** "6.12 21:05" 형식 */
function dateTime(iso) {
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return "";
  const pad = (n) => String(n).padStart(2, "0");
  return `${d.getFullYear()}.${d.getMonth() + 1}.${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

/**
 * 지난 AI 추천 기록 (DB의 ai_question / ai_answer 테이블)
 * "다시 추천받기"로 바뀌기 전 결과까지 전부 남아 있어서 언제든 다시 볼 수 있음.
 * reloadKey가 바뀌면(새로 추천받으면) 기록을 다시 불러옴
 */
function AiHistory({ kind, subject, reloadKey, onWrite }) {
  const [history, setHistory] = useState(null);
  const [open, setOpen] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    let cancelled = false;
    setError("");
    fetchPairingHistory(kind, subject)
      .then((h) => !cancelled && setHistory(h))
      .catch((e) => !cancelled && setError(errorMessage(e, "AI 기록을 불러오지 못했어요.")));
    return () => {
      cancelled = true;
    };
  }, [kind, subject, reloadKey]);

  // 다른 항목을 고르면 접기
  useEffect(() => setOpen(false), [kind, subject]);

  if (error) return <p className="err">{error}</p>;
  if (!history || history.total === 0) return null;

  return (
    <div className="history">
      <button className="history-toggle" type="button" aria-expanded={open} onClick={() => setOpen((o) => !o)}>
        {open ? "▾" : "▸"} 지난 AI 추천 기록 {history.total}건
      </button>
      {open && (
        <ol className="history-list">
          {history.entries.map((h) => (
            <li key={h.id}>
              <div className="history-meta">
                <span>{dateTime(h.askedAt)}</span>
                {h.refresh && <span className="tag">다시 추천</span>}
              </div>
              <ul>
                {h.items.map((i) => (
                  <li key={i.pairKey}>
                    <div>
                      <strong>{i.name}</strong>
                      {i.reason && <p>{i.reason}</p>}
                    </div>
                    <button className="write-btn" type="button" onClick={() => onWrite(i)}>✎ 글로 쓰기</button>
                  </li>
                ))}
              </ul>
            </li>
          ))}
          {history.total > history.entries.length && (
            <li className="muted">최근 {history.entries.length}건만 보여요.</li>
          )}
        </ol>
      )}
    </div>
  );
}
