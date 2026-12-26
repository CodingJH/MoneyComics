import Image from "next/image";
import type { Video } from "@/lib/api";
import { formatDate, formatViews, thumbUrl, watchUrl } from "@/lib/site";
import styles from "./VideoCard.module.css";

export default function VideoCard({ video, tall = false }: { video: Video; tall?: boolean }) {
  return (
    <a className={styles.card} href={watchUrl(video.youtubeId)} target="_blank" rel="noreferrer">
      <span className={tall ? `${styles.thumb} ${styles.tall}` : styles.thumb}>
        <Image src={thumbUrl(video.youtubeId)} alt="" fill sizes="(max-width: 640px) 100vw, (max-width: 1100px) 50vw, 33vw" />
        {video.type === "LIVE" && <span className={styles.live}>라이브</span>}
      </span>
      <h3>{video.title}</h3>
      <p>{formatDate(video.publishedAt)}, 조회수 {formatViews(video.views)}회</p>
    </a>
  );
}
