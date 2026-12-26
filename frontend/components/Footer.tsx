import Link from "next/link";
import { NAV, YOUTUBE_URL } from "@/lib/site";
import styles from "./Footer.module.css";

export default function Footer() {
  return (
    <footer className={styles.footer}>
      <div className={`wrap ${styles.inner}`}>
        <p className={styles.name}>머니코믹스</p>
        <nav aria-label="바닥글 메뉴" className={styles.nav}>
          {NAV.map((item) => <Link key={item.href} href={item.href}>{item.label}</Link>)}
          <a href={YOUTUBE_URL} target="_blank" rel="noreferrer">유튜브</a>
        </nav>
      </div>
    </footer>
  );
}
