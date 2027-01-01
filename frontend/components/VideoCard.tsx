import Image from "next/image";
import Link from "next/link";
import type { Video } from "@/lib/api";
import { formatDuration, formatViews, timeAgo, videoPath, watchUrl } from "@/lib/site";
import { findThumb } from "@/lib/thumb";
import CopyLink from "./CopyLink";
import LinkPending from "./LinkPending";
import { ExternalIcon, PlayIcon } from "./icons";
import styles from "./VideoCard.module.css";

type Props = {
  video: Video;
  layout?: "card" | "tall" | "row";
  /** 재생목록 안에서 볼 때의 재생목록 ID */
  list?: string;
  current?: boolean;
};

const SIZES = { card: "(max-width: 640px) 100vw, (max-width: 1100px) 50vw, 460px", tall: "640px", row: "200px" };

export default async function VideoCard({ video, layout = "card", list, current = false }: Props) {
  const live = video.type === "LIVE";
  const badge = live ? "라이브" : video.durationSec ? formatDuration(video.durationSec) : null;
  return (
    <div className={`${styles.card} ${styles[layout]}`} aria-current={current || undefined}>
      <div className={styles.thumb}>
        <Image src={await findThumb(video)} alt="" fill sizes={SIZES[layout]} />
        <span className={styles.play}><PlayIcon size={layout === "row" ? 20 : 26} /></span>
        {badge && <span className={live ? `${styles.badge} ${styles.live}` : styles.badge}>{badge}</span>}
      </div>
      <div className={styles.text}>
        <Link className={styles.link} href={videoPath(video.youtubeId, list)} title={video.title}>
          {video.title}
          <LinkPending />
        </Link>
        <span className={styles.meta}>{current ? "지금 보는 영상" : `조회수 ${formatViews(video.views)} · ${timeAgo(video.publishedAt)}`}</span>
      </div>
      {layout !== "row" && (
        <div className={styles.actions}>
          <CopyLink id={video.youtubeId} iconOnly />
          <a href={watchUrl(video.youtubeId)} target="_blank" rel="noreferrer" data-tip="유튜브에서 열기" aria-label="유튜브에서 열기"><ExternalIcon /></a>
        </div>
      )}
    </div>
  );
}
