"use client";

import Image from "next/image";
import { useState } from "react";
import { thumbUrl } from "@/lib/site";
import { PlayIcon } from "./icons";
import styles from "./Player.module.css";

type Props = { id: string; title: string; tall?: boolean };

/** 누르기 전에는 썸네일만 보여 준다. 유튜브 플레이어는 무거워서 재생할 때 불러온다. */
export default function Player({ id, title, tall = false }: Props) {
  const [playing, setPlaying] = useState(false);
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
      <Image src={thumbUrl(id)} alt="" fill preload sizes="(max-width: 1000px) 100vw, 900px" />
      <span className={styles.play}><PlayIcon size={38} /></span>
    </button>
  );
}
