"use client";

import { useId, useState } from "react";
import styles from "./Description.module.css";

const URL_PATTERN = /(https?:\/\/[^\s<>"']+)/g;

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
            i % 2 ? <a key={i} href={part} target="_blank" rel="noreferrer nofollow">{part}</a> : part)}
        </p>
      )}
      {long && <button type="button" aria-expanded={open} aria-controls={id} onClick={() => setOpen(!open)}>{open ? "간략히" : "더보기"}</button>}
    </div>
  );
}
