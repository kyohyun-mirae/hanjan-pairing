/**
 * 왼쪽 목록 패널 — 한잔페어링과 칵테일이 같이 쓴다.
 *  modes:   반반 전환 버튼 [{ value, label }]
 *  chips:   분류 또는 재료 칩 [{ value, label, pressed }]
 *  items:   목록 카드 [{ key, title, meta, highlight }]
 *  toolbar: 칩 아래에 넣을 추가 영역 (재료 선택 요약 등)
 */
export default function PickerPanel({
  modes, mode, onModeChange,
  query, onQueryChange, placeholder,
  chips, onChipClick, emptyChipsText,
  toolbar,
  items, selectedKey, onSelect, loading, error, emptyText = "맞는 항목이 없어요.",
  sourceNote,
}) {
  return (
    <div className="panel picker">
      <div className="seg" role="group" aria-label="고르는 방법">
        {modes.map((m) => (
          <button key={m.value} type="button" aria-pressed={mode === m.value} onClick={() => onModeChange(m.value)}>
            {m.label}
          </button>
        ))}
      </div>

      <input type="text" value={query} onChange={(e) => onQueryChange(e.target.value)} placeholder={placeholder} aria-label={placeholder} />

      <div className="chips">
        {chips.length === 0 && emptyChipsText && <span className="muted">{emptyChipsText}</span>}
        {chips.map((c) => (
          <button key={c.value} type="button" className="chip" aria-pressed={c.pressed} onClick={() => onChipClick(c.value)}>
            {c.label}
          </button>
        ))}
      </div>

      {toolbar}

      <div className="items">
        {loading && <p className="muted" style={{ margin: 0 }}>목록을 불러오는 중이에요…</p>}
        {error && <p className="err" style={{ margin: 0 }}>{error}</p>}
        {!loading && !error && items.length === 0 && <p className="muted" style={{ margin: 0 }}>{emptyText}</p>}
        {!loading && !error && items.map((it) => (
          <button key={it.key} type="button" className="item" aria-pressed={it.key === selectedKey} onClick={() => onSelect(it.key)}>
            <b>{it.title}</b>
            <span className={it.highlight ? "ok" : undefined}>{it.meta}</span>
          </button>
        ))}
      </div>

      {sourceNote && <p className="note" style={{ margin: 0 }}>{sourceNote}</p>}
    </div>
  );
}
