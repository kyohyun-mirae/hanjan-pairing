/**
 * 페이지 번호 버튼  ‹ 1 2 3 4 5 ›
 *  page: 지금 페이지(0부터), totalPages: 전체 페이지 수, onChange(새 페이지)
 *  번호는 지금 페이지 주변으로 최대 5개만 보여줌
 */
export default function Pagination({ page, totalPages, onChange }) {
  if (!totalPages || totalPages <= 1) return null;

  const WINDOW = 5;
  let start = Math.max(0, page - Math.floor(WINDOW / 2));
  const end = Math.min(totalPages, start + WINDOW);
  start = Math.max(0, end - WINDOW);
  const pages = [];
  for (let i = start; i < end; i++) pages.push(i);

  return (
    <nav className="pagination" aria-label="페이지">
      <button type="button" onClick={() => onChange(page - 1)} disabled={page === 0} aria-label="이전 페이지">‹</button>
      {start > 0 && (
        <>
          <button type="button" onClick={() => onChange(0)}>1</button>
          {start > 1 && <span className="muted">…</span>}
        </>
      )}
      {pages.map((p) => (
        <button key={p} type="button" aria-current={p === page ? "page" : undefined} onClick={() => onChange(p)}>
          {p + 1}
        </button>
      ))}
      {end < totalPages && (
        <>
          {end < totalPages - 1 && <span className="muted">…</span>}
          <button type="button" onClick={() => onChange(totalPages - 1)}>{totalPages}</button>
        </>
      )}
      <button type="button" onClick={() => onChange(page + 1)} disabled={page >= totalPages - 1} aria-label="다음 페이지">›</button>
    </nav>
  );
}
