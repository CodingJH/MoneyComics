"use client";

import { useLayoutEffect, useRef, type ReactNode } from "react";

type Props = { label: string; current: string; className?: string; children: ReactNode };

/** 안에서만 스크롤되는 목록. 지금 보는 영상이 가려져 있으면 목록만 움직여 보여 준다. */
export default function ScrollPanel({ label, current, className, children }: Props) {
  const ref = useRef<HTMLDivElement>(null);
  useLayoutEffect(() => {
    const box = ref.current;
    if (!box || box.scrollHeight <= box.clientHeight) return;
    const item = box.querySelector<HTMLElement>("[aria-current]");
    if (!item) { box.scrollTop = 0; return; }
    const top = item.getBoundingClientRect().top - box.getBoundingClientRect().top;
    if (top < 0 || top + item.offsetHeight > box.clientHeight) box.scrollTop += top - 12;
  }, [current]);
  return <div ref={ref} className={className} role="region" aria-label={label} tabIndex={0}>{children}</div>;
}
