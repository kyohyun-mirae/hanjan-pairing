import { useEffect, useMemo, useState } from "react";
import PickerPanel from "../components/PickerPanel.jsx";
import RecommendCard from "../components/RecommendCard.jsx";
import { fetchCocktails } from "../api/index.js";
import { errorMessage, storage } from "../api/client.js";

const MODES = [
  { value: "list", label: "칵테일 고르기" },
  { value: "ing", label: "재료로 찾기" },
];
const BASES = ["진", "보드카", "럼", "데킬라", "위스키", "리큐어·기타"];
const ALWAYS_HAVE = ["ice", "water", "salt", "sugar"];   // 집에 있다고 보는 재료

/** 칵테일: 한잔페어링과 같은 구성 (왼쪽 목록 | 오른쪽 레시피 + 어울리는 안주) */
export default function CocktailPage() {
  const [data, setData] = useState({ source: "", cocktails: [] });
  const [loadState, setLoadState] = useState({ loading: true, error: "" });
  const [mode, setMode] = useState("list");
  const [base, setBase] = useState("전체");
  const [query, setQuery] = useState("");
  const [selectedId, setSelectedId] = useState(null);
  // 내 재료는 브라우저에 저장 (회원별로 저장하려면 [DB] user_ingredient 테이블)
  const [owned, setOwned] = useState(() => new Set(storage.get("ownedIngredients", ["gin", "tonic water", "lime"])));

  useEffect(() => {
    fetchCocktails()
      .then((d) => {
        setData(d);
        setLoadState({ loading: false, error: "" });
      })
      .catch((e) => setLoadState({ loading: false, error: errorMessage(e, "칵테일을 불러오지 못했어요.") }));
  }, []);

  const toggleOwned = (key) => {
    setOwned((prev) => {
      const next = new Set(prev);
      next.has(key) ? next.delete(key) : next.add(key);
      storage.set("ownedIngredients", [...next]);
      return next;
    });
  };
  const clearOwned = () => {
    setOwned(new Set());
    storage.set("ownedIngredients", []);
  };

  // 재료별 등장 횟수 (많이 쓰는 재료부터 칩으로 보여줌)
  const ingredientIndex = useMemo(() => {
    const m = new Map();
    data.cocktails.forEach((c) => c.ingredients.forEach((i) => {
      const v = m.get(i.key) || { key: i.key, label: i.label, n: 0 };
      v.n += 1;
      m.set(i.key, v);
    }));
    return [...m.values()].sort((a, b) => b.n - a.n || a.label.localeCompare(b.label, "ko"));
  }, [data.cocktails]);

  const q = query.trim();
  let chips;
  let items;
  let readyCount = 0;
  if (mode === "list") {
    const bases = ["전체", ...BASES.filter((b) => data.cocktails.some((c) => c.base === b))];
    chips = bases.map((b) => ({ value: b, label: b, pressed: b === base }));
    items = data.cocktails
      .filter((c) => (base === "전체" || c.base === base) && (!q || c.name.includes(q) || c.nameEn.toLowerCase().includes(q.toLowerCase())))
      .map((c) => ({ key: c.id, title: c.name, meta: `${c.base} · ${c.glass}` }));
  } else {
    const matched = ingredientIndex.filter((i) => !q || i.label.includes(q) || i.key.includes(q.toLowerCase()));
    chips = (q ? matched : matched.slice(0, 24)).map((i) => ({ value: i.key, label: i.label, pressed: owned.has(i.key) }));
    const rows = data.cocktails
      .map((c) => ({ c, miss: c.ingredients.filter((i) => !owned.has(i.key) && !ALWAYS_HAVE.includes(i.key)) }))
      .sort((a, b) => a.miss.length - b.miss.length || a.c.name.localeCompare(b.c.name, "ko"));
    readyCount = rows.filter((r) => r.miss.length === 0).length;
    items = rows.map(({ c, miss }) => ({
      key: c.id,
      title: c.name,
      highlight: miss.length === 0,
      meta: miss.length === 0
        ? "바로 만들 수 있어요"
        : `부족: ${miss.slice(0, 2).map((i) => i.label).join(", ")}${miss.length > 2 ? ` 외 ${miss.length - 2}` : ""}`,
    }));
  }

  const selected = data.cocktails.find((c) => c.id === selectedId);

  const changeMode = (m) => {
    setMode(m);
    setQuery("");
  };

  return (
    <section>
      <h1>오늘은 어떤 한 잔?</h1>
      <p className="lead">목록에서 칵테일을 고르면 레시피와 어울리는 안주를 함께 보여줘요. 집에 있는 재료로 찾을 수도 있어요.</p>
      <div className="explore">
        <PickerPanel
          modes={MODES} mode={mode} onModeChange={changeMode}
          query={query} onQueryChange={setQuery}
          placeholder={mode === "list" ? "칵테일 이름으로 찾기" : "재료 이름으로 찾기"}
          chips={chips}
          onChipClick={mode === "list" ? setBase : toggleOwned}
          emptyChipsText={mode === "ing" ? "맞는 재료가 없어요." : ""}
          toolbar={mode === "ing" && (
            <div className="row between">
              <span className="muted">{owned.size ? `바로 만들 수 있는 칵테일 ${readyCount}개` : "가진 재료를 골라 보세요."}</span>
              <button className="btn ghost small" type="button" onClick={clearOwned}>재료 선택 해제</button>
            </div>
          )}
          items={items} selectedKey={selectedId} onSelect={setSelectedId}
          loading={loadState.loading} error={loadState.error}
          emptyText="맞는 칵테일이 없어요."
          sourceNote={data.source === "API"
            ? `칵테일 목록: TheCocktailDB API에서 받아온 ${data.cocktails.length}개`
            : data.source === "SAMPLE"
              ? `칵테일 목록: 예시 데이터 ${data.cocktails.length}개 (서버가 TheCocktailDB에 연결하지 못했어요)`
              : ""}
        />
        <div className="side">
          <Recipe cocktail={selected} owned={owned} />
          <RecommendCard kind="COCKTAIL" subject={selected?.name} placeholder="칵테일을 고르면 어울리는 안주가 여기에 나와요." />
        </div>
      </div>
    </section>
  );
}

function Recipe({ cocktail, owned }) {
  if (!cocktail) {
    return <div className="panel"><p className="muted" style={{ margin: 0 }}>왼쪽 목록에서 칵테일을 골라 보세요.</p></div>;
  }
  return (
    <div className="panel">
      <div className="row between">
        <h3>{cocktail.name} 만드는 법</h3>
        <span className="source">{cocktail.base}</span>
      </div>
      <p className="muted" style={{ margin: "4px 0 0", fontSize: ".9rem" }}>
        {cocktail.nameEn} · {cocktail.category} · {cocktail.glass}
      </p>
      <ul className="result-list">
        {cocktail.ingredients.map((i) => (
          <li key={i.key}>
            <div>
              <strong>{i.label}</strong>
              {!owned.has(i.key) && !ALWAYS_HAVE.includes(i.key) && <span className="muted" style={{ fontSize: ".85rem" }}> (없음)</span>}
            </div>
            <span className="money muted">{i.amount}</span>
          </li>
        ))}
      </ul>
      <p style={{ margin: "14px 0 0" }}>{cocktail.instructions}</p>
      {!cocktail.translated && <p className="note">조리법은 API 원문(영어)이에요. 실서비스에서는 저장할 때 번역해 DB에 넣어요.</p>}
    </div>
  );
}
