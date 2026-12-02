import { useEffect, useRef, useState } from "react";
import { calculateSettlement } from "../api/index.js";
import { errorMessage, storage } from "../api/client.js";
import { won } from "../utils/format.js";

const EXAMPLE = {
  members: ["교현", "동우", "민지", "서준"],
  unit: 100,
  rounds: [
    { id: 1, name: "1차 삼겹살집", amount: 128000, payer: "동우", attendees: ["교현", "동우", "민지", "서준"] },
    { id: 2, name: "2차 포차", amount: 54000, payer: "민지", attendees: ["교현", "동우", "민지"] },
  ],
  done: {},
};

/**
 * 더치페이 — 차수마다 계산한 사람(총무)과 참석자가 다를 수 있음.
 * 입력은 브라우저에 저장하고, 계산은 서버(POST /api/settlements/calculate)가 한다.
 * [DB] 정산 내역을 저장·공유하려면 서버의 SettlementService 주석 참고 (settlement 관련 테이블)
 */
export default function DutchPage() {
  const [dutch, setDutch] = useState(() => storage.get("dutch", EXAMPLE));
  const [name, setName] = useState("");
  const [result, setResult] = useState(null);
  const [error, setError] = useState("");
  const [copyMsg, setCopyMsg] = useState("");
  const textRef = useRef(null);

  const update = (fn) => setDutch((d) => {
    const next = fn(structuredClone(d));
    storage.set("dutch", next);
    return next;
  });

  // 입력이 바뀌면 0.3초 뒤 서버에 계산 요청 (타이핑할 때마다 요청하지 않도록)
  useEffect(() => {
    const timer = setTimeout(() => {
      calculateSettlement({
        members: dutch.members,
        unit: dutch.unit,
        rounds: dutch.rounds.map(({ name: n, amount, payer, attendees }) => ({ name: n, amount, payer, attendees })),
      })
        .then((r) => {
          setResult(r);
          setError("");
        })
        .catch((e) => setError(errorMessage(e, "정산을 계산하지 못했어요.")));
    }, 300);
    return () => clearTimeout(timer);
  }, [dutch.members, dutch.unit, dutch.rounds]);

  const addMember = (e) => {
    e.preventDefault();
    const n = name.trim();
    if (!n || dutch.members.includes(n)) return;
    update((d) => {
      d.members.push(n);
      d.rounds.forEach((r) => r.attendees.push(n));
      return d;
    });
    setName("");
  };
  const removeMember = (m) => update((d) => {
    d.members = d.members.filter((x) => x !== m);
    d.rounds.forEach((r) => {
      r.attendees = r.attendees.filter((x) => x !== m);
      if (r.payer === m) r.payer = r.attendees[0] || d.members[0] || "";
    });
    return d;
  });
  const setRound = (id, patch) => update((d) => {
    d.rounds = d.rounds.map((r) => (r.id === id ? { ...r, ...patch } : r));
    return d;
  });
  const toggleAttendee = (r, m) => setRound(r.id, {
    attendees: r.attendees.includes(m) ? r.attendees.filter((x) => x !== m) : [...r.attendees, m],
  });
  const addRound = () => update((d) => {
    const last = d.rounds[d.rounds.length - 1];
    const id = d.rounds.reduce((max, r) => Math.max(max, r.id), 0) + 1;
    d.rounds.push({ id, name: `${d.rounds.length + 1}차`, amount: 0, payer: last?.payer || d.members[0] || "", attendees: [...d.members] });
    return d;
  });
  const removeRound = (id) => update((d) => {
    d.rounds = d.rounds.filter((r) => r.id !== id);
    return d;
  });
  const transferKey = (t) => `${t.from}>${t.to}>${t.amount}`;
  const toggleDone = (t) => update((d) => {
    const k = transferKey(t);
    if (d.done[k]) delete d.done[k];
    else d.done[k] = true;
    return d;
  });

  const shareText = result && result.total > 0
    ? `[한잔페어링 더치페이]\n총 ${won(result.total)}\n` +
      dutch.rounds.filter((r) => r.amount > 0 && r.attendees.length).map((r) => `- ${r.name} ${won(r.amount)} (${r.payer} 계산, ${r.attendees.length}명)`).join("\n") +
      "\n\n송금할 돈\n" + (result.transfers.length ? result.transfers.map((t) => `${t.from} → ${t.to}: ${won(t.amount)}`).join("\n") : "없음")
    : "";

  const copy = () => {
    navigator.clipboard.writeText(shareText)
      .then(() => setCopyMsg("복사했어요. 단톡방에 붙여넣으세요."))
      .catch(() => {
        const range = document.createRange();
        range.selectNodeContents(textRef.current);
        const sel = window.getSelection();
        sel.removeAllRanges();
        sel.addRange(range);
        setCopyMsg("텍스트를 선택해 두었어요. 직접 복사하세요.");
      });
  };

  return (
    <section>
      <h1>더치페이</h1>
      <p className="lead">1차, 2차마다 계산한 사람과 참석한 사람이 달라도, 누가 누구에게 얼마를 보내면 되는지 한 번에 정리해요.</p>
      <div className="dutch">
        <div style={{ display: "grid", gap: 20 }}>
          <div className="panel">
            <h3>함께한 사람</h3>
            <div className="chips" style={{ marginTop: 10 }}>
              {dutch.members.length === 0 && <span className="muted">이름을 추가하세요.</span>}
              {dutch.members.map((m) => (
                <span className="member" key={m}>
                  {m}
                  <button type="button" onClick={() => removeMember(m)} aria-label={`${m} 빼기`}>×</button>
                </span>
              ))}
            </div>
            <form className="row" style={{ marginTop: 12 }} onSubmit={addMember}>
              <input type="text" value={name} onChange={(e) => setName(e.target.value)} placeholder="이름 추가" maxLength={10} aria-label="이름" style={{ flex: 1, minWidth: 140 }} />
              <button className="btn small" type="submit">추가</button>
            </form>
            <label className="f" htmlFor="unit">송금액 올림 단위</label>
            <select id="unit" value={dutch.unit} onChange={(e) => update((d) => ({ ...d, unit: Number(e.target.value) }))}>
              <option value={1}>1원 (그대로)</option>
              <option value={10}>10원</option>
              <option value={100}>100원</option>
              <option value={1000}>1,000원</option>
            </select>
          </div>

          <div className="panel">
            <div className="row between">
              <h3>차수별 금액</h3>
              <button className="btn ghost small" type="button" onClick={addRound}>차수 추가</button>
            </div>
            <div style={{ display: "grid", gap: 12, marginTop: 12 }}>
              {dutch.rounds.length === 0 && <p className="muted" style={{ margin: 0 }}>차수를 추가하세요.</p>}
              {dutch.rounds.map((r) => (
                <div className="round" key={r.id}>
                  <div className="row">
                    <input type="text" value={r.name} onChange={(e) => setRound(r.id, { name: e.target.value })} aria-label="차수 이름" />
                    <input type="number" value={r.amount || ""} min={0} step={100} inputMode="numeric" placeholder="금액(원)"
                           onChange={(e) => setRound(r.id, { amount: Math.max(0, Number(e.target.value) || 0) })} aria-label={`${r.name} 금액`} />
                  </div>
                  <div className="row">
                    <label htmlFor={`payer-${r.id}`} className="muted" style={{ fontSize: ".9rem", whiteSpace: "nowrap" }}>계산한 사람</label>
                    <select id={`payer-${r.id}`} value={r.payer} onChange={(e) => setRound(r.id, { payer: e.target.value })} style={{ flex: 1, minWidth: 120 }}>
                      {dutch.members.map((m) => <option key={m} value={m}>{m}</option>)}
                    </select>
                    <button className="btn ghost small" type="button" onClick={() => removeRound(r.id)}>차수 삭제</button>
                  </div>
                  <div>
                    <span className="muted" style={{ fontSize: ".9rem" }}>참석한 사람</span>
                    <div className="chips" style={{ marginTop: 6 }}>
                      {dutch.members.map((m) => (
                        <button key={m} type="button" className="chip" aria-pressed={r.attendees.includes(m)} onClick={() => toggleAttendee(r, m)}>{m}</button>
                      ))}
                    </div>
                  </div>
                  <p className="muted" style={{ margin: 0, fontSize: ".9rem" }}>
                    {!r.amount ? "금액을 입력하세요."
                      : !r.attendees.length ? "참석자를 한 명 이상 고르세요."
                      : `${r.attendees.length}명 · 1인당 ${won(r.amount / r.attendees.length)} · ${r.payer}이(가) 계산`}
                  </p>
                </div>
              ))}
            </div>
          </div>
        </div>

        <div className="panel">
          <h3>정산 결과</h3>
          {error && <p className="err">{error}</p>}
          {!error && (!result || result.total === 0) && (
            <p className="muted">사람과 차수별 금액, 계산한 사람을 입력하면 누가 누구에게 보낼지 여기에 나와요.</p>
          )}
          {!error && result && result.total > 0 && (
            <>
              <p className="muted" style={{ margin: "8px 0 0" }}>총 금액</p>
              <div className="total money">{won(result.total)}</div>
              {result.skippedRounds.length > 0 && <p className="err">{result.skippedRounds.join(", ")}은(는) 참석자나 계산한 사람이 없어 계산에서 뺐어요.</p>}

              <h3 style={{ marginTop: 18 }}>이렇게 보내면 끝나요</h3>
              {result.transfers.length === 0 ? (
                <p className="muted">각자 낸 돈이 자기 몫과 같아서 보낼 돈이 없어요.</p>
              ) : (
                <ul className="transfers">
                  {result.transfers.map((t) => {
                    const sent = !!dutch.done[transferKey(t)];
                    return (
                      <li key={transferKey(t)} className={sent ? "sent" : undefined}>
                        <span><b>{t.from}</b> → <b>{t.to}</b></span>
                        <span className="money">{won(t.amount)}</span>
                        <button className="chip" type="button" aria-pressed={sent} onClick={() => toggleDone(t)}>{sent ? "보냄" : "보냄 표시"}</button>
                      </li>
                    );
                  })}
                </ul>
              )}
              <p className="note">
                {result.transfers.length}번만 보내면 정산이 끝나요.
                {dutch.unit > 1 && result.roundingExtra > 0 && ` ${won(dutch.unit)} 단위로 올림해서 받는 사람이 합쳐서 ${won(result.roundingExtra)} 더 받아요.`}
              </p>

              <h3 style={{ marginTop: 18 }}>사람별 내역</h3>
              <div className="table-wrap" style={{ marginTop: 8 }}>
                <table className="res" style={{ minWidth: 0 }}>
                  <thead><tr><th>이름</th><th className="money">먼저 낸 돈</th><th className="money">내 몫</th><th className="money">정산</th></tr></thead>
                  <tbody>
                    {result.people.map((p) => (
                      <tr key={p.name}>
                        <td>{p.name}</td>
                        <td className="money">{p.paid ? won(p.paid) : "-"}</td>
                        <td className="money">{won(p.share)}</td>
                        <td className="money">
                          <b className={p.balance > 0 ? "plus" : p.balance < 0 ? "minus" : "muted"}>
                            {p.balance > 0 ? `받을 돈 ${won(p.balance)}` : p.balance < 0 ? `보낼 돈 ${won(-p.balance)}` : "없음"}
                          </b>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              <pre className="copy" ref={textRef}>{shareText}</pre>
              <div className="row">
                <button className="btn small" type="button" onClick={copy}>정산 내용 복사</button>
                <span className="muted" role="status">{copyMsg}</span>
              </div>
            </>
          )}
        </div>
      </div>
    </section>
  );
}
