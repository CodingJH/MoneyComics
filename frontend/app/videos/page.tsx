import type { Metadata } from "next";
import Form from "next/form";
import Link from "next/link";
import VideoCard from "@/components/VideoCard";
import cards from "@/components/VideoCard.module.css";
import { getVideos, type VideoType } from "@/lib/api";
import styles from "./videos.module.css";

export const metadata: Metadata = { title: "영상" };

const TYPES = [
  { value: "", label: "전체" },
  { value: "video", label: "영상" },
  { value: "shorts", label: "쇼츠" },
  { value: "live", label: "라이브" },
];

const first = (v: string | string[] | undefined) => (Array.isArray(v) ? v[0] : v) ?? "";

function hrefFor(q: string, type: string) {
  const params = new URLSearchParams();
  if (q) params.set("q", q);
  if (type) params.set("type", type);
  return params.size ? `/videos?${params}` : "/videos";
}

export default async function Videos({ searchParams }: PageProps<"/videos">) {
  const params = await searchParams;
  const q = first(params.q).trim();
  const type = TYPES.find((t) => t.value === first(params.type))?.value ?? "";
  const videos = await getVideos({ q, type: (type.toUpperCase() as VideoType) || undefined });

  return (
    <div className={`wrap ${styles.page}`}>
      <h1>영상</h1>
      <div className={styles.tools}>
        <nav aria-label="영상 종류" className={styles.types}>
          {TYPES.map((t) => (
            <Link key={t.value} href={hrefFor(q, t.value)} aria-current={t.value === type ? "page" : undefined}>{t.label}</Link>
          ))}
        </nav>
        <Form action="/videos" className={styles.search} role="search">
          {type && <input type="hidden" name="type" value={type} />}
          <input key={q} type="search" name="q" defaultValue={q} placeholder="제목으로 검색" aria-label="영상 제목 검색" />
          <button type="submit">검색</button>
        </Form>
      </div>
      {videos.length ? (
        <div className={type === "shorts" ? cards.shorts : cards.grid}>
          {videos.map((v) => <VideoCard key={v.youtubeId} video={v} tall={type === "shorts"} />)}
        </div>
      ) : (
        <div className={styles.empty}>
          <p>조건에 맞는 영상이 없습니다.</p>
          <Link className="button" href="/videos">전체 영상 보기</Link>
        </div>
      )}
    </div>
  );
}
