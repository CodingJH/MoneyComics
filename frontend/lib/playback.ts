/** 브라우저에서만 쓰는 재생 도우미. 유튜브 공식 재생 제어 기능(IFrame API)을 쓴다. */
export type YouTubePlayer = {
  seekTo(seconds: number, allowSeekAhead: boolean): void;
  playVideo(): void;
  getCurrentTime(): number;
  getDuration(): number;
};
type Events = { onReady?: () => void; onStateChange?: (e: { data: number }) => void; onError?: (e: { data: number }) => void };
type YouTubeApi = { Player: new (frame: HTMLIFrameElement, options: { host: string; events: Events }) => YouTubePlayer };
declare global {
  interface Window { YT?: Partial<YouTubeApi>; onYouTubeIframeAPIReady?: () => void }
}

export const PLAYER_HOST = "https://www.youtube-nocookie.com";
export const ENDED = 0;
export const PLAYING = 1;
export const PAUSED = 2;

let api: Promise<YouTubeApi> | undefined;
/** 처음 재생할 때 한 번만 불러온다. 실패해도 영상은 그대로 재생된다. */
export function loadYouTubeApi() {
  return (api ??= new Promise<YouTubeApi>((resolve, reject) => {
    if (window.YT?.Player) return resolve(window.YT as YouTubeApi);
    window.onYouTubeIframeAPIReady = () => resolve(window.YT as YouTubeApi);
    const script = document.createElement("script");
    script.src = "https://www.youtube.com/iframe_api";
    script.onerror = () => { api = undefined; script.remove(); reject(new Error("유튜브 재생 제어 기능을 불러오지 못했습니다.")); };
    document.head.append(script);
  }));
}

/* 저장이 막힌 브라우저에서는 기억하지 않을 뿐 재생에는 지장이 없다. */
const load = (key: string) => { try { return localStorage.getItem(key); } catch { return null; } };
const store = (key: string, value: string) => { try { localStorage.setItem(key, value); } catch { /* 무시 */ } };

const AUTO_NEXT = "autoNext";
export const isAutoNext = () => load(AUTO_NEXT) !== "off";
export const setAutoNext = (on: boolean) => store(AUTO_NEXT, on ? "on" : "off");

const POSITIONS = "positions";
const KEEP = 50;
type Positions = [id: string, seconds: number][];
function positions(): Positions {
  try {
    const list: unknown = JSON.parse(load(POSITIONS) ?? "[]");
    return Array.isArray(list) ? list.filter((p) => Array.isArray(p) && typeof p[0] === "string" && Number.isFinite(p[1])) : [];
  } catch { return []; }
}
export const savedPosition = (id: string) => positions().find(([key]) => key === id)?.[1] ?? 0;
/** 거의 처음이거나 거의 끝이면 다음에 처음부터 보도록 지운다. 최근에 본 50개만 남긴다. */
export function savePosition(id: string, seconds: number, duration: number) {
  const others = positions().filter(([key]) => key !== id);
  const keep = seconds > 10 && duration > 0 && seconds < duration - 15;
  store(POSITIONS, JSON.stringify(keep ? [[id, Math.floor(seconds)], ...others].slice(0, KEEP) : others));
}

const SEEK = "player:seek";
/** 페이지 어디서든 플레이어를 원하는 장면으로 보낸다. */
export const seekPlayer = (seconds: number) => window.dispatchEvent(new CustomEvent<number>(SEEK, { detail: seconds }));
export function onSeek(run: (seconds: number) => void) {
  const listen = (e: Event) => run((e as CustomEvent<number>).detail);
  window.addEventListener(SEEK, listen);
  return () => window.removeEventListener(SEEK, listen);
}
