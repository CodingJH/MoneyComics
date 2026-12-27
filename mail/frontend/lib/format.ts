import type { Person } from "./api";

const time = new Intl.DateTimeFormat("ko-KR", { hour: "numeric", minute: "2-digit" });
const day = new Intl.DateTimeFormat("ko-KR", { month: "long", day: "numeric" });
const full = new Intl.DateTimeFormat("ko-KR", { year: "numeric", month: "numeric", day: "numeric" });
const exact = new Intl.DateTimeFormat("ko-KR", { dateStyle: "full", timeStyle: "short" });

/** 오늘은 시각, 올해는 월일, 그 전은 연월일. */
export function shortDate(iso: string | null) {
  if (!iso) return "";
  const date = new Date(iso);
  const now = new Date();
  if (date.toDateString() === now.toDateString()) return time.format(date);
  return (date.getFullYear() === now.getFullYear() ? day : full).format(date);
}
export const fullDate = (iso: string | null) => (iso ? exact.format(new Date(iso)) : "");

export const displayName = (p?: Person) => p?.name || p?.address || "(알 수 없음)";
export const personText = (p: Person) => (p.name ? `${p.name} <${p.address}>` : p.address);
/** 받는 사람 칸에 넣을 값. 이름에 쉼표가 있어도 한 사람으로 읽히게 따옴표로 감싼다. */
export const personInput = (p: Person) => (p.name ? `"${p.name.replace(/["\\]/g, "")}" <${p.address}>` : p.address);

export function fileSize(bytes: number) {
  if (bytes < 1024) return `${Math.max(0, bytes)}B`;
  if (bytes < 1024 * 1024) return `${Math.round(bytes / 1024)}KB`;
  return `${(bytes / 1024 / 1024).toFixed(1)}MB`;
}
