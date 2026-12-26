"use client";

import { useEffect, useState } from "react";
import { isAutoNext, setAutoNext } from "@/lib/playback";
import styles from "./AutoNextToggle.module.css";

/** 영상이 끝나면 다음 영상으로 넘어갈지 정한다. 고른 값은 이 브라우저에 기억된다. */
export default function AutoNextToggle() {
  const [on, setOn] = useState(true);
  useEffect(() => setOn(isAutoNext()), []);
  return (
    <button type="button" role="switch" aria-checked={on} className={styles.toggle} onClick={() => { setAutoNext(!on); setOn(!on); }}>
      자동 재생<span />
    </button>
  );
}
