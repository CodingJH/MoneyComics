"use client";

import { useEffect, useState } from "react";
import { TheaterIcon } from "./icons";

const KEY = "theater";
const read = () => { try { return localStorage.getItem(KEY) === "on"; } catch { return false; } };
const write = (on: boolean) => { try { localStorage.setItem(KEY, on ? "on" : "off"); } catch { /* 저장이 막혀 있으면 이번에만 적용한다. */ } };

/** 유튜브의 영화관 모드. 다시 재생하지 않도록 플레이어는 그대로 두고 배치만 CSS로 바꾼다. */
export default function TheaterToggle({ className }: { className?: string }) {
  const [on, setOn] = useState(false);

  useEffect(() => setOn(read()), []);
  useEffect(() => {
    document.documentElement.toggleAttribute("data-theater", on);
    return () => document.documentElement.removeAttribute("data-theater");
  }, [on]);
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key.toLowerCase() !== "t" || e.ctrlKey || e.metaKey || e.altKey) return;
      if ((e.target as HTMLElement).closest("input, textarea, select")) return;
      setOn((old) => { write(!old); return !old; });
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, []);

  return (
    <button type="button" className={className} aria-pressed={on} title="단축키 T" onClick={() => { write(!on); setOn(!on); }}>
      <TheaterIcon />{on ? "기본 크기" : "크게 보기"}
    </button>
  );
}
