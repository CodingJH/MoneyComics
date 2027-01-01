import type { Metadata } from "next";
import Image from "next/image";
import { notFound } from "next/navigation";
import Link from "next/link";
import AutoNextToggle from "@/components/AutoNextToggle";
import CopyLink from "@/components/CopyLink";
import Description from "@/components/Description";
import LinkPending from "@/components/LinkPending";
import Player from "@/components/Player";
import ScrollPanel from "@/components/ScrollPanel";
import TheaterToggle from "@/components/TheaterToggle";
import VideoCard from "@/components/VideoCard";
import { ExternalIcon, LeftIcon, PlaylistIcon, RightIcon } from "@/components/icons";
import { getChannel, getPrograms, getRelated, getVideo, getVideos } from "@/lib/api";
import { formatDate, formatViews, SUBSCRIBE_URL, videoPath, watchUrl } from "@/lib/site";
import { findThumb } from "@/lib/thumb";
import styles from "./watch.module.css";

const summary = (text: string | null) => text?.replace(/\s+/g, " ").trim().slice(0, 150) || undefined;

export async function generateMetadata({ params }: PageProps<"/videos/[id]">): Promise<Metadata> {
  const video = await getVideo((await params).id);
  if (!video) return { title: "찾는 영상이 없습니다" };
  return {
    title: video.title,
    description: summary(video.description),
    alternates: { canonical: videoPath(video.youtubeId) },
    openGraph: { title: video.title, description: summary(video.description), type: "video.other", images: await findThumb(video) },
    twitter: { card: "summary_large_image" },
  };
}

/** ?list= 로 들어오면 그 프로그램을 재생목록으로 보여 준다. */
async function getPlaylist(list: string | string[] | undefined) {
  if (typeof list !== "string" || !list) return null;
  const program = (await getPrograms()).find((p) => p.playlistId === list);
  return program ? { program, videos: (await getVideos({ program: list, size: 48 })).items } : null;
}

export default async function Watch({ params, searchParams }: PageProps<"/videos/[id]">) {
  const video = await getVideo((await params).id);
  if (!video) notFound();
  const [channel, related, playlist, thumb] = await Promise.all([getChannel(), getRelated(video.youtubeId), getPlaylist((await searchParams).list), findThumb(video)]);
  const shorts = video.type === "SHORTS";
  const list = playlist?.program.playlistId;
  const index = playlist?.videos.findIndex((v) => v.youtubeId === video.youtubeId) ?? -1;
  const previous = index > 0 ? playlist?.videos[index - 1] : undefined;
  const next = index >= 0 ? playlist?.videos[index + 1] : undefined;
  // 재생목록에서는 다음 편, 그 밖에는 추천 첫 영상으로 이어진다. 쇼츠는 하나씩 본다.
  const upNext = playlist ? next : shorts ? undefined : related[0];

  const jsonLd = {
    "@context": "https://schema.org",
    "@type": "VideoObject",
    name: video.title,
    description: summary(video.description) ?? video.title,
    thumbnailUrl: thumb,
    uploadDate: video.publishedAt,
    embedUrl: `https://www.youtube.com/embed/${video.youtubeId}`,
    ...(video.durationSec ? { duration: `PT${video.durationSec}S` } : {}),
  };

  return (
    <div className={`wrap ${styles.layout}`} data-shorts={shorts || undefined}>
      <script type="application/ld+json" dangerouslySetInnerHTML={{ __html: JSON.stringify(jsonLd).replace(/</g, "\\u003c") }} />
      <div className={styles.stage}>
        <Player key={video.youtubeId} id={video.youtubeId} title={video.title} thumb={thumb} tall={shorts} autoStart next={upNext && { href: videoPath(upNext.youtubeId, list), title: upNext.title }} />
      </div>
      <article className={styles.info}>
        <h1>{video.title}</h1>
        <div className={styles.owner}>
          <Image src="/brand/moneycomics.jpg" alt="" width={44} height={44} />
          <p><strong>{channel.name}</strong><span>구독자 {channel.subscribers}명</span></p>
          <a className="button red" href={SUBSCRIBE_URL} target="_blank" rel="noreferrer">구독</a>
          <div className={styles.tools}>
            {!shorts && <TheaterToggle className={`button ${styles.theater}`} />}
            <CopyLink id={video.youtubeId} className="button" />
            <a className="button" href={watchUrl(video.youtubeId)} target="_blank" rel="noreferrer"><ExternalIcon />유튜브에서 열기</a>
          </div>
        </div>
        <Description key={video.youtubeId} heading={`조회수 ${formatViews(video.views)} · ${formatDate(video.publishedAt)}`} text={video.description} />
      </article>
      {playlist ? (
        <aside className={styles.side}>
          <div className={styles.head}>
            <div>
              <h2><Link href={`/videos?program=${list}`}><PlaylistIcon size={22} />{playlist.program.name}</Link></h2>
              {index >= 0 && <span>{index + 1} / {playlist.videos.length}</span>}
            </div>
            <div className={styles.controls}>
              {upNext && <AutoNextToggle />}
              <div className={styles.steps}>
                {previous && <Link className={styles.step} href={videoPath(previous.youtubeId, list)} aria-label="이전 영상" title="이전 영상"><LeftIcon /><LinkPending /></Link>}
                {next && <Link className={styles.step} href={videoPath(next.youtubeId, list)} aria-label="다음 영상" title="다음 영상"><RightIcon /><LinkPending /></Link>}
              </div>
            </div>
          </div>
          <ScrollPanel label="재생목록" current={video.youtubeId} className={styles.list}>
            {playlist.videos.map((v) => <VideoCard key={v.youtubeId} video={v} layout="row" list={list} current={v.youtubeId === video.youtubeId} />)}
          </ScrollPanel>
        </aside>
      ) : related.length > 0 && (
        <aside className={styles.side}>
          <div className={styles.head}><h2>{shorts ? "다른 쇼츠" : "다음에 볼 영상"}</h2>{upNext && <AutoNextToggle />}</div>
          <ScrollPanel label={shorts ? "다른 쇼츠" : "다음에 볼 영상"} current={video.youtubeId} className={shorts ? `${styles.list} ${styles.two}` : styles.list}>
            {related.map((v) => <VideoCard key={v.youtubeId} video={v} layout={shorts ? "tall" : "row"} />)}
          </ScrollPanel>
        </aside>
      )}
    </div>
  );
}
