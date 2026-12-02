import { useEffect, useState } from "react";
import { fetchRanking } from "../api/index.js";

/** 인기 조합 (좋아요 집계). refreshKey가 바뀌면 다시 불러온다 */
export default function Ranking({ refreshKey }) {
  const [rows, setRows] = useState([]);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    fetchRanking()
      .then((r) => {
        setRows(r);
        setFailed(false);
      })
      .catch(() => setFailed(true));
  }, [refreshKey]);

  return (
    <aside className="panel">
      <h3>인기 조합</h3>
      {failed && <p className="muted">랭킹을 불러오지 못했어요.</p>}
      {!failed && rows.length === 0 && <p className="muted">아직 좋아요를 받은 조합이 없어요.</p>}
      <ol className="rank">
        {rows.map((r) => (
          <li key={`${r.left}|${r.right}`}>
            <span>{r.left} + {r.right}</span>
            <span className="n">♥ {r.likes}</span>
          </li>
        ))}
      </ol>
    </aside>
  );
}
