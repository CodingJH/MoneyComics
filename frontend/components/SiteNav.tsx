"use client";

import Form from "next/form";
import Link from "next/link";
import { usePathname, useSearchParams } from "next/navigation";
import { useEffect, useRef } from "react";
import { NAV } from "@/lib/site";
import LinkPending from "./LinkPending";
import { LiveIcon, MailIcon, PlaylistIcon, SearchIcon, ShortsIcon, VideoIcon } from "./icons";
import styles from "./Header.module.css";

const ICONS = [VideoIcon, ShortsIcon, LiveIcon, PlaylistIcon, MailIcon];

type Props = { current?: string; q?: string; onNavigate: () => void };

/** 주소를 읽기 전에도 같은 모양으로 그릴 수 있도록 표시 부분을 나눴다. */
export function NavView({ current, q = "", onNavigate }: Props) {
  const input = useRef<HTMLInputElement>(null);
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key !== "/" || (e.target as HTMLElement).closest("input, textarea, select")) return;
      if (!input.current?.offsetParent) return;
      e.preventDefault();
      input.current.select();
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, []);

  return (
    <>
      <nav aria-label="주 메뉴" className={styles.nav}>
        {NAV.map((item, i) => {
          const Icon = ICONS[i];
          return (
            <Link key={item.href} href={item.href} onClick={onNavigate} aria-current={item.href === current ? "page" : undefined}>
              <Icon />{item.label}<LinkPending />
            </Link>
          );
        })}
      </nav>
      <Form action="/videos" className={styles.search} role="search" onSubmit={onNavigate}>
        <input ref={input} key={q} type="search" name="q" defaultValue={q} placeholder="영상 검색" aria-label="영상 제목 검색" title="단축키 /" required />
        <button type="submit" aria-label="검색" data-tip="검색"><SearchIcon /></button>
      </Form>
    </>
  );
}

export default function SiteNav({ onNavigate }: { onNavigate: () => void }) {
  const path = usePathname();
  const params = useSearchParams();
  let current: string | undefined;
  if (path === "/videos" && !params.get("q")) {
    const type = params.get("type");
    current = params.get("program") ? "/#programs" : type === "shorts" || type === "live" ? `/videos?type=${type}` : "/videos";
  }
  return <NavView current={current} q={path === "/videos" ? params.get("q") ?? "" : ""} onNavigate={onNavigate} />;
}
