import { useEffect, useState } from "react";
import { fetchDrinkProducts } from "../api/index.js";
import { errorMessage } from "../api/client.js";

const PAGE = 12;

/** 고른 술 종류의 전통주 제품 목록 (한국농수산식품유통공사 전통주정보) */
export default function ProductList({ typeId, typeName }) {
  const [products, setProducts] = useState([]);
  const [state, setState] = useState({ loading: true, error: "" });
  const [query, setQuery] = useState("");
  const [shown, setShown] = useState(PAGE);

  useEffect(() => {
    let cancelled = false;
    setState({ loading: true, error: "" });
    setQuery("");
    setShown(PAGE);
    fetchDrinkProducts(typeId)
      .then((p) => {
        if (cancelled) return;
        setProducts(p);
        setState({ loading: false, error: "" });
      })
      .catch((e) => !cancelled && setState({ loading: false, error: errorMessage(e, "제품 목록을 불러오지 못했어요.") }));
    return () => {
      cancelled = true;
    };
  }, [typeId]);

  const q = query.trim();
  const filtered = products.filter((p) => !q || p.name.includes(q) || (p.breweryName || "").includes(q));

  return (
    <div className="panel">
      <div className="row between">
        <h3>{typeName} 제품</h3>
        <span className="source">{products.length}개</span>
      </div>
      {state.loading && <p className="muted">불러오는 중이에요…</p>}
      {state.error && <p className="err">{state.error}</p>}
      {!state.loading && !state.error && (
        <>
          <input type="text" value={query} onChange={(e) => { setQuery(e.target.value); setShown(PAGE); }}
                 placeholder="제품명이나 양조장으로 찾기" aria-label={`${typeName} 제품 찾기`} style={{ marginTop: 12 }} />
          <ul className="products">
            {filtered.slice(0, shown).map((p) => (
              <li key={p.id}>
                <div className="row between">
                  <strong>{p.name}</strong>
                  <span className="money muted">
                    {p.abv?.length ? `${p.abv.join("·")}도` : ""}{p.volumeMl?.length ? ` · ${p.volumeMl.join("·")}ml` : ""}
                  </span>
                </div>
                {p.breweryName && (
                  <p className="muted">
                    {p.homepage ? <a href={p.homepage} target="_blank" rel="noreferrer">{p.breweryName}</a> : p.breweryName}
                  </p>
                )}
                {p.features && <p>{p.features}</p>}
              </li>
            ))}
          </ul>
          {filtered.length === 0 && <p className="muted">맞는 제품이 없어요.</p>}
          {filtered.length > shown && (
            <button className="btn ghost small" type="button" onClick={() => setShown((s) => s + PAGE)} style={{ marginTop: 10 }}>
              더 보기 ({filtered.length - shown}개 남음)
            </button>
          )}
          <p className="note">출처: 한국농수산식품유통공사 전통주정보</p>
        </>
      )}
    </div>
  );
}
