import Link from "next/link";
import { NAV, YOUTUBE_URL } from "@/lib/site";
import styles from "./Footer.module.css";

export default function Footer() {
  return (
    <footer className={styles.footer}>
      <div className={`wrap ${styles.inner}`}>
        <p className={styles.name}>㈜슈카친구들</p>
        <nav aria-label="바닥글 메뉴" className={styles.nav}>
          {NAV.map((item) => <Link key={item.href} href={item.href}>{item.label}</Link>)}
          <a href={YOUTUBE_URL} target="_blank" rel="noreferrer">유튜브 채널</a>
        </nav>
        <p className={styles.legal}>
          영상과 채널 정보는 YouTube에서 가져옵니다.{" "}
          <a href="https://www.youtube.com/t/terms" target="_blank" rel="noreferrer">YouTube 서비스 약관</a>{" "}
          <a href="https://policies.google.com/privacy" target="_blank" rel="noreferrer">Google 개인정보처리방침</a>
        </p>
      </div>
    </footer>
  );
}
