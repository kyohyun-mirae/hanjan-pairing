export const won = (n) => `${Math.round(n).toLocaleString("ko-KR")}원`;

/** "2026-11-23T20:10:00" → "11.23" */
export function shortDate(iso) {
  if (!iso) return "";
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return "";
  return `${d.getMonth() + 1}.${String(d.getDate()).padStart(2, "0")}`;
}
