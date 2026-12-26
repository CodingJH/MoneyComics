const API_BASE_URL = process.env.API_BASE_URL ?? "http://localhost:8080";

export type Channel = {
  name: string;
  tagline: string;
  url: string;
  contactEmail: string;
  subscribers: string;
  videoCount: string;
  since: string;
  asOf: string;
};

export type Program = { playlistId: string; name: string; description: string };

export type VideoType = "VIDEO" | "SHORTS" | "LIVE";

export type Video = {
  youtubeId: string;
  title: string;
  publishedAt: string;
  views: number;
  type: VideoType;
};

async function get<T>(path: string): Promise<T> {
  const res = await fetch(`${API_BASE_URL}${path}`, {
    cache: "no-store",
    signal: AbortSignal.timeout(5000),
  });
  if (!res.ok) throw new Error(`API ${path} 응답 ${res.status}`);
  return res.json() as Promise<T>;
}

export const getChannel = () => get<Channel>("/api/channel");
export const getPrograms = () => get<Program[]>("/api/programs");

export function getVideos(filter: { q?: string; type?: VideoType } = {}) {
  const params = new URLSearchParams();
  if (filter.q) params.set("q", filter.q);
  if (filter.type) params.set("type", filter.type);
  return get<Video[]>(`/api/videos?${params}`);
}
