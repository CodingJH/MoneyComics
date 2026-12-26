import type { Metadata } from "next";
import Link from "next/link";
import LinkPending from "@/components/LinkPending";
import VideoCard from "@/components/VideoCard";
import cards from "@/components/VideoCard.module.css";
import { getPrograms, getVideos, type VideoType } from "@/lib/api";
import styles from "./videos.module.css";

const TYPES = [
  { value: "", label: "전체" },
  { value: "video", label: "영상" },
  { value: "shorts", label: "쇼츠" },
  { value: "live", label: "라이브" },
];
const SORTS = [
  { value: "", label: "최신순" },
  { value: "popular", label: "인기순" },
];

type State = { q: string; type: string; program: string; sort: string; page: number };

const first = (v: string | string[] | undefined) => (Array.isArray(v) ? v[0] : v) ?? "";
const pick = (options: { value: string }[], v: string) => (options.some((o) => o.value === v) ? v : "");

function readState(params: Record<string, string | string[] | undefined>): State {
  return {
    q: first(params.q).trim().slice(0, 100),
    type: pick(TYPES, first(params.type)),
    program: first(params.program),
    sort: pick(SORTS, first(params.sort)),
    page: Math.min(Math.max(Number.parseInt(first(params.page), 10) || 1, 1), 10000),
  };
}

function hrefFor(state: State, change: Partial<State>) {
  const next = { ...state, page: 1, ...change };
  const params = new URLSearchParams();
  for (const key of ["q", "type", "program", "sort"] as const) if (next[key]) params.set(key, next[key]);
  if (next.page > 1) params.set("page", String(next.page));
  return params.size ? `/videos?${params}` : "/videos";
}

const heading = (state: State, programName?: string) =>
  state.q ? `'${state.q}' 검색 결과` : programName ?? (TYPES.find((t) => t.value && t.value === state.type)?.label ?? "전체 영상");

export async function generateMetadata({ searchParams }: PageProps<"/videos">): Promise<Metadata> {
  const state = readState(await searchParams);
  const program = state.program ? (await getPrograms()).find((p) => p.playlistId === state.program) : undefined;
  return { title: heading(state, program?.name) };
}

export default async function Videos({ searchParams }: PageProps<"/videos">) {
  const state = readState(await searchParams);
  const [programs, result] = await Promise.all([
    getPrograms(),
    getVideos({
      q: state.q,
      type: (state.type.toUpperCase() as VideoType) || undefined,
      program: state.program,
      sort: state.sort ? "POPULAR" : "LATEST",
      page: state.page,
    }),
  ]);
  const program = programs.find((p) => p.playlistId === state.program);
  const pages = Math.max(1, Math.ceil(result.total / result.size));
  const tall = state.type === "shorts" || (result.items.length > 0 && result.items.every((v) => v.type === "SHORTS"));

  return (
    <div className={`wrap ${styles.page}`}>
      <h1>{heading(state, program?.name)}</h1>
      <p className={styles.count}>{program && !state.q ? `${program.description} · ` : ""}{result.total.toLocaleString("ko-KR")}개</p>

      <div className={styles.filters}>
        <nav aria-label="영상 종류" className={styles.chips}>
          {TYPES.map((t) => (
            <Link key={t.value} href={hrefFor(state, { type: t.value })} aria-current={t.value === state.type || undefined}>{t.label}<LinkPending /></Link>
          ))}
        </nav>
        <nav aria-label="정렬" className={styles.sorts}>
          {SORTS.map((s) => (
            <Link key={s.value} href={hrefFor(state, { sort: s.value })} aria-current={s.value === state.sort || undefined}>{s.label}<LinkPending /></Link>
          ))}
        </nav>
      </div>
      <nav aria-label="프로그램" className={`${styles.chips} ${styles.programs}`}>
        {programs.map((p) => (
          <Link
            key={p.playlistId}
            href={hrefFor(state, { program: p.playlistId === state.program ? "" : p.playlistId })}
            aria-current={p.playlistId === state.program || undefined}
          >
            {p.name}<LinkPending />
          </Link>
        ))}
      </nav>

      {result.items.length ? (
        <div className={tall ? cards.shorts : cards.grid}>
          {result.items.map((v) => <VideoCard key={v.youtubeId} video={v} layout={tall ? "tall" : "card"} list={program?.playlistId} />)}
        </div>
      ) : (
        <div className={styles.empty}>
          <p>조건에 맞는 영상이 없습니다. 검색어를 줄이거나 필터를 풀어 보세요.</p>
          <Link className="button" href="/videos">전체 영상 보기</Link>
        </div>
      )}

      {pages > 1 && (
        <nav aria-label="페이지" className={styles.pager}>
          {state.page > 1 && <Link className="button" href={hrefFor(state, { page: Math.min(state.page - 1, pages) })}>이전<LinkPending /></Link>}
          <span>{state.page} / {pages}</span>
          {state.page < pages && <Link className="button" href={hrefFor(state, { page: state.page + 1 })}>다음<LinkPending /></Link>}
        </nav>
      )}
    </div>
  );
}
