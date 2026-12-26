"use client";

import { useEffect, useRef, useState, type ReactNode } from "react";
import { LeftIcon, RightIcon } from "./icons";
import styles from "./Shelf.module.css";

/** 옆으로 넘겨 보는 줄. 넘길 것이 남은 쪽에만 화살표가 나온다. */
export default function Shelf({ label, children }: { label: string; children: ReactNode }) {
  const row = useRef<HTMLDivElement>(null);
  const [edge, setEdge] = useState({ left: false, right: false });

  useEffect(() => {
    const el = row.current;
    if (!el) return;
    const update = () => {
      const left = el.scrollLeft > 4;
      const right = el.scrollLeft + el.clientWidth < el.scrollWidth - 4;
      setEdge((old) => (old.left === left && old.right === right ? old : { left, right }));
    };
    const observer = new ResizeObserver(update);
    observer.observe(el);
    el.addEventListener("scroll", update, { passive: true });
    return () => { observer.disconnect(); el.removeEventListener("scroll", update); };
  }, []);

  const move = (direction: 1 | -1) => {
    const el = row.current;
    el?.scrollBy({ left: direction * el.clientWidth * 0.85, behavior: matchMedia("(prefers-reduced-motion: reduce)").matches ? "auto" : "smooth" });
  };

  return (
    <div className={styles.shelf}>
      <div ref={row} className={styles.row} role="group" aria-label={label}>{children}</div>
      {edge.left && <button type="button" className={styles.left} onClick={() => move(-1)} aria-label="이전 목록"><LeftIcon /></button>}
      {edge.right && <button type="button" className={styles.right} onClick={() => move(1)} aria-label="다음 목록"><RightIcon /></button>}
    </div>
  );
}
