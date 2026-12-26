import { cache } from "react";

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

export type Program = { playlistId: string; name: string; description: string; coverVideoId: string | null };

export type VideoType = "VIDEO" | "SHORTS" | "LIVE";

export type Video = {
  youtubeId: string;
  title: string;
  description: string | null;
  publishedAt: string;
  views: number;
  durationSec: number | null;
  type: VideoType;
};

export type VideoPage = { items: Video[]; total: number; page: number; size: number };

export type VideoFilter = {
  q?: string;
  type?: VideoType;
  program?: string;
  sort?: "LATEST" | "POPULAR";
  page?: number;
  size?: number;
};

/** 1분 동안 결과를 재사용한다. 검색어는 종류가 끝없이 많아 재사용하지 않는다. */
async function get<T>(path: string, reuse = true): Promise<T | null> {
  const res = await fetch(`${API_BASE_URL}${path}`, {
    ...(reuse ? { next: { revalidate: 60 } } : { cache: "no-store" as const }),
    signal: AbortSignal.timeout(5000),
  });
  if (res.status === 404) return null;
  if (!res.ok) throw new Error(`API ${path} 응답 ${res.status}`);
  return res.json() as Promise<T>;
}

async function must<T>(path: string, reuse = true): Promise<T> {
  const data = await get<T>(path, reuse);
  if (data === null) throw new Error(`API ${path} 응답 404`);
  return data;
}

export const getChannel = cache(() => must<Channel>("/api/channel"));
export const getPrograms = cache(() => must<Program[]>("/api/programs"));
export const getVideo = cache((id: string) => get<Video>(`/api/videos/${encodeURIComponent(id)}`));
export const getRelated = (id: string) => must<Video[]>(`/api/videos/${encodeURIComponent(id)}/related`);

export function getVideos(filter: VideoFilter = {}) {
  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(filter)) {
    if (value !== undefined && value !== "") params.set(key, String(value));
  }
  return must<VideoPage>(`/api/videos?${params}`, !filter.q);
}
