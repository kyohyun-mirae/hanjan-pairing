import { useEffect, useMemo, useState } from "react";
import PickerPanel from "../components/PickerPanel.jsx";
import RecommendCard from "../components/RecommendCard.jsx";
import Ranking from "../components/Ranking.jsx";
import ProductList from "../components/ProductList.jsx";
import { fetchDrinks, fetchFoods } from "../api/index.js";
import { errorMessage } from "../api/client.js";

const MODES = [
  { value: "drink", label: "술 고르기" },
  { value: "food", label: "안주 고르기" },
];

const abvText = (range) => {
  if (!range || range.length === 0) return "";
  const [lo, hi] = range;
  return lo === hi || hi == null ? `${lo}도` : `${lo}~${hi}도`;
};

/** 이름이나 별칭(참이슬 → 소주, 치킨 → 닭튀김)에 검색어가 들어 있으면 보여줌 */
const matches = (item, q) => !q || item.name.includes(q) || (item.aliases || []).some((a) => a.includes(q));

/** 한잔페어링: 술 종류·안주 목록에서 하나를 고르면 반대쪽 목록 안에서 AI가 추천 */
export default function PairingPage() {
  const [data, setData] = useState({ drink: { categories: [], items: [] }, food: { categories: [], items: [] } });
  const [loadState, setLoadState] = useState({ loading: true, error: "" });
  const [mode, setMode] = useState("drink");
  const [category, setCategory] = useState("전체");
  const [query, setQuery] = useState("");
  const [selectedId, setSelectedId] = useState(null);
  const [rankKey, setRankKey] = useState(0);

  useEffect(() => {
    Promise.all([fetchDrinks(), fetchFoods()])
      .then(([d, f]) => {
        setData({
          drink: { categories: d.categories.map((c) => c.name), items: d.drinks },
          food: { categories: f.categories, items: f.foods },
        });
        setLoadState({ loading: false, error: "" });
      })
      .catch((e) => setLoadState({ loading: false, error: errorMessage(e, "목록을 불러오지 못했어요.") }));
  }, []);

  const { categories, items: list } = data[mode];
  const categoryOf = (i) => (mode === "drink" ? i.categoryName : i.category);
  const q = query.trim();

  const filtered = useMemo(
    () => list.filter((i) => (category === "전체" || categoryOf(i) === category) && matches(i, q)),
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [list, category, q, mode]
  );

  const items = filtered.map((i) => {
    const alias = q && !i.name.includes(q) ? (i.aliases || []).find((a) => a.includes(q)) : null;
    const detail = mode === "drink"
      ? abvText(i.abvRange)
      : i.nutrition?.kcal != null ? `${i.nutrition.kcal}kcal/${i.nutrition.basis}` : "";
    return {
      key: i.id,
      title: i.name,
      meta: alias ? `'${alias}' 검색됨` : [categoryOf(i), detail].filter(Boolean).join(" · "),
    };
  });

  const selected = list.find((i) => i.id === selectedId);

  const changeMode = (m) => {
    setMode(m);
    setCategory("전체");
    setQuery("");
    setSelectedId(null);
  };

  return (
    <section>
      <h1>오늘 뭐랑 마셔요?</h1>
      <p className="lead">목록에서 술이나 안주를 고르면, 반대쪽 목록 중에서 어울리는 것을 AI가 골라 이유와 함께 알려줘요.</p>
      <div className="explore">
        <PickerPanel
          modes={MODES} mode={mode} onModeChange={changeMode}
          query={query} onQueryChange={setQuery}
          placeholder={mode === "drink" ? "술 이름으로 찾기 (예: 참이슬, 막걸리)" : "안주 이름으로 찾기 (예: 치킨, 파전)"}
          chips={["전체", ...categories].map((c) => ({ value: c, label: c, pressed: c === category }))}
          onChipClick={setCategory}
          items={items} selectedKey={selectedId} onSelect={setSelectedId}
          loading={loadState.loading} error={loadState.error}
          emptyText={q ? `'${q}'에 맞는 항목이 없어요.` : "맞는 항목이 없어요."}
          sourceNote={loadState.loading ? "" : mode === "drink"
            ? `술 ${list.length}종 · 주세법 주종 분류 + 한국농수산식품유통공사 전통주정보`
            : `안주 ${list.length}개 · 식약처 음식 표준데이터 (열량은 100g 기준)`}
        />
        <div className="side">
          {mode === "drink" && selected && <DrinkInfo drink={selected} />}
          {mode === "food" && selected && <FoodInfo food={selected} />}
          <RecommendCard
            kind={mode === "drink" ? "DRINK" : "FOOD"}
            subject={selected?.name}
            placeholder="왼쪽 목록에서 하나를 골라 보세요."
            onLikeChange={() => setRankKey((k) => k + 1)}
          />
          {mode === "drink" && selected?.productCount > 0 && <ProductList typeId={selected.id} typeName={selected.name} />}
          <Ranking refreshKey={rankKey} />
        </div>
      </div>
    </section>
  );
}

function DrinkInfo({ drink }) {
  return (
    <div className="panel">
      <div className="row between">
        <h3>{drink.name}</h3>
        <span className="source">{drink.categoryName} · {abvText(drink.abvRange)}</span>
      </div>
      {drink.description && <p style={{ margin: "8px 0 0" }}>{drink.description}</p>}
      {drink.tags?.length > 0 && (
        <div className="chips" style={{ marginTop: 10 }}>
          {drink.tags.map((t) => <span key={t} className="tag">{t}</span>)}
        </div>
      )}
      {drink.aliases?.length > 0 && <p className="note">이렇게도 찾을 수 있어요: {drink.aliases.join(", ")}</p>}
    </div>
  );
}

function FoodInfo({ food }) {
  const n = food.nutrition || {};
  const rows = [["열량", n.kcal, "kcal"], ["단백질", n.protein, "g"], ["지방", n.fat, "g"], ["탄수화물", n.carbohydrate, "g"], ["나트륨", n.sodium, "mg"]]
    .filter(([, v]) => v != null);
  return (
    <div className="panel">
      <div className="row between">
        <h3>{food.name}</h3>
        <span className="source">{food.category}</span>
      </div>
      {food.tags?.length > 0 && (
        <div className="chips" style={{ marginTop: 10 }}>
          {food.tags.map((t) => <span key={t} className="tag">{t}</span>)}
        </div>
      )}
      {rows.length > 0 && (
        <dl className="nutrition">
          {rows.map(([label, v, unit]) => (
            <div key={label}><dt>{label}</dt><dd>{v}{unit}</dd></div>
          ))}
        </dl>
      )}
      <p className="note" style={{ marginTop: 8 }}>
        {n.basis || "100g"}당 · 식약처 음식 표준데이터{food.aliases?.length ? ` · 다른 이름: ${food.aliases.join(", ")}` : ""}
      </p>
    </div>
  );
}
