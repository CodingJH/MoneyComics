import Image from "next/image";
import Link from "next/link";
import type { Video } from "@/lib/api";
import { formatDuration, formatViews, thumbUrl, timeAgo, videoPath } from "@/lib/site";
import { PlayIcon } from "./icons";
import styles from "./VideoCard.module.css";

type Props = { video: Video; layout?: "card" | "tall" | "row" };

export default function VideoCard({ video, layout = "card" }: Props) {
  const badge = video.type === "LIVE" ? "라이브" : video.durationSec ? formatDuration(video.durationSec) : null;
  const sizes = layout === "card" ? "(max-width: 640px) 100vw, (max-width: 1100px) 50vw, 400px" : "240px";
  return (
    <Link className={`${styles.card} ${styles[layout]}`} href={videoPath(video.youtubeId)}>
      <span className={styles.thumb}>
        <Image src={thumbUrl(video.youtubeId)} alt="" fill sizes={layout === "tall" ? "560px" : sizes} />
        <span className={styles.play}><PlayIcon size={24} /></span>
        {badge && <span className={video.type === "LIVE" ? `${styles.badge} ${styles.live}` : styles.badge}>{badge}</span>}
      </span>
      <span className={styles.text}>
        <strong>{video.title}</strong>
        <span className={styles.meta}>조회수 {formatViews(video.views)} · {timeAgo(video.publishedAt)}</span>
      </span>
    </Link>
  );
}
