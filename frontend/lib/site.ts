export const SITE_URL = process.env.SITE_URL ?? "http://localhost:3000";
export const YOUTUBE_URL = "https://www.youtube.com/@moneymoneycomics";
export const SUBSCRIBE_URL = `${YOUTUBE_URL}?sub_confirmation=1`;

export const NAV = [
  { href: "/videos", label: "영상" },
  { href: "/videos?type=shorts", label: "쇼츠" },
  { href: "/videos?type=live", label: "라이브" },
  { href: "/#programs", label: "프로그램" },
  { href: "/#contact", label: "제휴 문의" },
];

export const videoPath = (id: string, list?: string) => `/videos/${id}${list ? `?list=${encodeURIComponent(list)}` : ""}`;
export const watchUrl = (id: string) => `https://www.youtube.com/watch?v=${id}`;
export const shareUrl = (id: string) => `https://youtu.be/${id}`;
export const thumbUrl = (id: string, size = "hq720") => `https://i.ytimg.com/vi/${id}/${size}.jpg`;

const dateFormat = new Intl.DateTimeFormat("ko-KR", { dateStyle: "long", timeZone: "Asia/Seoul" });
export const formatDate = (iso: string) => dateFormat.format(new Date(iso));

/** 유튜브처럼 "3시간 전"으로 보여 준다. */
export function timeAgo(iso: string, now = Date.now()) {
  const minutes = Math.max(0, Math.floor((now - Date.parse(iso)) / 60000));
  if (minutes < 1) return "방금 전";
  if (minutes < 60) return `${minutes}분 전`;
  const hours = Math.floor(minutes / 60);
  if (hours < 24) return `${hours}시간 전`;
  const days = Math.floor(hours / 24);
  if (days < 7) return `${days}일 전`;
  if (days < 30) return `${Math.floor(days / 7)}주 전`;
  if (days < 365) return `${Math.floor(days / 30)}개월 전`;
  return `${Math.floor(days / 365)}년 전`;
}

export function formatViews(n: number) {
  if (n < 1000) return `${n}회`;
  const [value, unit] = n < 10000 ? [n / 1000, "천"] : [n / 10000, "만"];
  return `${value < 10 ? Math.floor(value * 10) / 10 : Math.floor(value).toLocaleString("ko-KR")}${unit}회`;
}

/** 3723 → 1:02:03 */
export function formatDuration(sec: number) {
  const h = Math.floor(sec / 3600);
  const m = Math.floor((sec % 3600) / 60);
  const s = String(sec % 60).padStart(2, "0");
  return h ? `${h}:${String(m).padStart(2, "0")}:${s}` : `${m}:${s}`;
}
