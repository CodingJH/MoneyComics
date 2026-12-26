"use client";

import Image from "next/image";
import { useEffect, useState } from "react";
import { thumbUrl } from "@/lib/site";
import { PlayIcon } from "./icons";
import styles from "./Player.module.css";

type Props = { id: string; title: string; tall?: boolean; autoStart?: boolean };

/**
 * autoStart: 사이트에서 영상을 눌러 들어오면 바로 재생한다. 없으면 누를 때까지 썸네일을 보여 준다.
 * 주소로 직접 들어온 경우에는 브라우저가 소리 나는 자동 재생을 막으므로 썸네일을 먼저 보여 준다.
 */
export default function Player({ id, title, tall = false, autoStart = false }: Props) {
  const [playing, setPlaying] = useState(false);
  useEffect(() => { if (autoStart && navigator.userActivation?.hasBeenActive) setPlaying(true); }, [autoStart]);
  const className = tall ? `${styles.player} ${styles.tall}` : styles.player;

  if (playing) {
    return (
      <div className={className}>
        <iframe
          src={`https://www.youtube-nocookie.com/embed/${id}?autoplay=1&playsinline=1&rel=0`}
          title={title}
          allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share"
          referrerPolicy="strict-origin-when-cross-origin"
          allowFullScreen
        />
      </div>
    );
  }
  return (
    <button type="button" className={className} onClick={() => setPlaying(true)} aria-label={`${title} 재생`}>
      <Image src={thumbUrl(id)} alt="" fill preload sizes="(max-width: 1000px) 100vw, 75vw" />
      <span className={styles.play}><PlayIcon size={38} /></span>
    </button>
  );
}
