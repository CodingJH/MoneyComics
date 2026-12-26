"use client";

import { Fragment, useId, useState } from "react";
import { seekPlayer } from "@/lib/playback";
import styles from "./Description.module.css";

const URL_PATTERN = /(https?:\/\/[^\s<>"']+)/g;
/** 줄 맨 앞의 시간(0:28, 1:01:54)만 목차로 본다. "저녁 6:30" 같은 시각과 헷갈리지 않게 한다. */
const TIME_PATTERN = /^((?:\d{1,2}:)?\d{1,2}:\d{2})(?=\s)/gm;

const seconds = (time: string) => time.split(":").reduce((sum, part) => sum * 60 + Number(part), 0);

function withTimes(text: string) {
  return text.split(TIME_PATTERN).map((part, i) =>
    i % 2 ? <button key={i} type="button" className={styles.time} aria-label={`${part} 장면으로 이동`} onClick={() => seekPlayer(seconds(part))}>{part}</button> : part);
}

export default function Description({ heading, text }: { heading: string; text: string | null }) {
  const [open, setOpen] = useState(false);
  const id = useId();
  const long = !!text && (text.length > 140 || text.split("\n").length > 3);
  return (
    <div className={styles.box}>
      <strong>{heading}</strong>
      {text && (
        <p id={id} className={long && !open ? styles.short : undefined}>
          {text.split(URL_PATTERN).map((part, i) =>
            i % 2 ? <a key={i} href={part} target="_blank" rel="noreferrer nofollow">{part}</a> : <Fragment key={i}>{long && !open ? part : withTimes(part)}</Fragment>)}
        </p>
      )}
      {long && <button type="button" aria-expanded={open} aria-controls={id} onClick={() => setOpen(!open)}>{open ? "간략히" : "더보기"}</button>}
    </div>
  );
}
