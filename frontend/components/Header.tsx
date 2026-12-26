"use client";

import Image from "next/image";
import Link from "next/link";
import { Suspense, useEffect, useState } from "react";
import { SUBSCRIBE_URL } from "@/lib/site";
import { CloseIcon, MenuIcon } from "./icons";
import SiteNav, { NavView } from "./SiteNav";
import styles from "./Header.module.css";

export default function Header() {
  const [open, setOpen] = useState(false);
  const close = () => setOpen(false);

  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => e.key === "Escape" && setOpen(false);
    const desktop = window.matchMedia("(min-width: 1201px)");
    const onDesktop = () => desktop.matches && setOpen(false);
    document.body.style.overflow = "hidden";
    window.addEventListener("keydown", onKey);
    desktop.addEventListener("change", onDesktop);
    return () => {
      document.body.style.overflow = "";
      window.removeEventListener("keydown", onKey);
      desktop.removeEventListener("change", onDesktop);
    };
  }, [open]);

  return (
    <header className={styles.header}>
      <div className={`wrap ${styles.bar}`}>
        <Link href="/" className={styles.logo} onClick={close}>
          <Image src="/brand/moneycomics.jpg" alt="" width={40} height={40} />
          머니코믹스
        </Link>
        <div id="site-menu" className={open ? `${styles.menu} ${styles.open}` : styles.menu}>
          <Suspense fallback={<NavView onNavigate={close} />}><SiteNav onNavigate={close} /></Suspense>
        </div>
        <a className={styles.subscribe} href={SUBSCRIBE_URL} target="_blank" rel="noreferrer">구독</a>
        <button
          type="button"
          className={styles.toggle}
          aria-label={open ? "메뉴 닫기" : "메뉴와 검색 열기"}
          aria-expanded={open}
          aria-controls="site-menu"
          onClick={() => setOpen(!open)}
        >
          {open ? <CloseIcon /> : <MenuIcon />}
        </button>
      </div>
    </header>
  );
}
