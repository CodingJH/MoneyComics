export const YOUTUBE_URL = "https://www.youtube.com/@moneymoneycomics";

export const NAV = [
  { href: "/#about", label: "채널 소개" },
  { href: "/#programs", label: "프로그램" },
  { href: "/videos", label: "영상" },
  { href: "/#contact", label: "제휴 문의" },
];

export const watchUrl = (id: string) => `https://www.youtube.com/watch?v=${id}`;
export const playlistUrl = (id: string) => `https://www.youtube.com/playlist?list=${id}`;
export const thumbUrl = (id: string) => `https://i.ytimg.com/vi/${id}/hq720.jpg`;

const dateFormat = new Intl.DateTimeFormat("ko-KR", { dateStyle: "long", timeZone: "Asia/Seoul" });
export const formatDate = (iso: string) => dateFormat.format(new Date(iso));

export const formatViews = (n: number) =>
  n >= 10000 ? `${(n / 10000).toFixed(1).replace(/\.0$/, "")}만` : n.toLocaleString("ko-KR");
