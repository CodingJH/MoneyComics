import type { Metadata } from "next";
import Image from "next/image";
import { notFound } from "next/navigation";
import Player from "@/components/Player";
import VideoCard from "@/components/VideoCard";
import cards from "@/components/VideoCard.module.css";
import { getChannel, getRelated, getVideo } from "@/lib/api";
import { formatDate, formatViews, SUBSCRIBE_URL, thumbUrl, videoPath, watchUrl } from "@/lib/site";
import styles from "./watch.module.css";

const summary = (text: string | null) => text?.replace(/\s+/g, " ").trim().slice(0, 150) || undefined;

export async function generateMetadata({ params }: PageProps<"/videos/[id]">): Promise<Metadata> {
  const video = await getVideo((await params).id);
  if (!video) return { title: "찾는 영상이 없습니다" };
  return {
    title: video.title,
    description: summary(video.description),
    alternates: { canonical: videoPath(video.youtubeId) },
    openGraph: { title: video.title, description: summary(video.description), type: "video.other", images: thumbUrl(video.youtubeId) },
    twitter: { card: "summary_large_image" },
  };
}

export default async function Watch({ params }: PageProps<"/videos/[id]">) {
  const video = await getVideo((await params).id);
  if (!video) notFound();
  const [channel, related] = await Promise.all([getChannel(), getRelated(video.youtubeId)]);
  const shorts = video.type === "SHORTS";

  const jsonLd = {
    "@context": "https://schema.org",
    "@type": "VideoObject",
    name: video.title,
    description: summary(video.description) ?? video.title,
    thumbnailUrl: thumbUrl(video.youtubeId),
    uploadDate: video.publishedAt,
    embedUrl: `https://www.youtube.com/embed/${video.youtubeId}`,
    ...(video.durationSec ? { duration: `PT${video.durationSec}S` } : {}),
  };

  return (
    <div className={`wrap ${styles.layout}`}>
      <script type="application/ld+json" dangerouslySetInnerHTML={{ __html: JSON.stringify(jsonLd).replace(/</g, "\\u003c") }} />
      <article>
        <Player key={video.youtubeId} id={video.youtubeId} title={video.title} tall={shorts} />
        <h1>{video.title}</h1>
        <div className={styles.owner}>
          <Image src="/brand/moneycomics.jpg" alt="" width={44} height={44} />
          <p><strong>{channel.name}</strong><span>구독자 {channel.subscribers}명</span></p>
          <a className="button red" href={SUBSCRIBE_URL} target="_blank" rel="noreferrer">구독</a>
          <a className="button" href={watchUrl(video.youtubeId)} target="_blank" rel="noreferrer">유튜브에서 열기</a>
        </div>
        <div className={styles.description}>
          <strong>조회수 {formatViews(video.views)} · {formatDate(video.publishedAt)}</strong>
          {video.description && (
            <details>
              <summary>영상 설명 보기</summary>
              <p>{video.description}</p>
            </details>
          )}
        </div>
      </article>
      {related.length > 0 && (
        <aside>
          <h2>{shorts ? "다른 쇼츠" : "다음에 볼 영상"}</h2>
          <div className={shorts ? cards.shorts : styles.list}>
            {related.map((v) => <VideoCard key={v.youtubeId} video={v} layout={shorts ? "tall" : "row"} />)}
          </div>
        </aside>
      )}
    </div>
  );
}
