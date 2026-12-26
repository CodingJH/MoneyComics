import type { Metadata } from "next";
import Image from "next/image";
import Link from "next/link";
import VideoCard from "@/components/VideoCard";
import cards from "@/components/VideoCard.module.css";
import { getChannel, getPrograms, getVideos } from "@/lib/api";
import { formatDate, playlistUrl, thumbUrl, watchUrl } from "@/lib/site";
import styles from "./page.module.css";

export const metadata: Metadata = { title: { absolute: "머니코믹스 | 실컷 웃다보면 이해되는 경제" } };

export default async function Home() {
  const [channel, programs, videos] = await Promise.all([getChannel(), getPrograms(), getVideos()]);
  const full = videos.filter((v) => v.type !== "SHORTS");
  const featured = full.find((v) => v.type === "VIDEO") ?? full[0];
  const latest = full.filter((v) => v !== featured).slice(0, 6);
  const shorts = videos.filter((v) => v.type === "SHORTS").slice(0, 5);

  return (
    <>
      <section className={`wrap ${styles.hero}`}>
        <h1>실컷 웃다보면<br />이해되는 <mark>경제</mark></h1>
        <div className={styles.lead}>
          <p>주식 시황부터 직장인 이야기까지, 어려운 돈 이야기를 예능처럼 풀어내는 유튜브 채널입니다.</p>
          <a className="button" href={channel.url} target="_blank" rel="noreferrer">유튜브에서 보기</a>
        </div>
        {featured && (
          <a className={styles.featured} href={watchUrl(featured.youtubeId)} target="_blank" rel="noreferrer">
            <Image src={thumbUrl(featured.youtubeId)} alt="" fill preload sizes="(max-width: 1520px) 100vw, 1376px" />
            <span className={styles.caption}>
              <span>최신 영상</span>
              <strong>{featured.title}</strong>
            </span>
          </a>
        )}
      </section>

      <section id="about" className={`wrap section ${styles.about}`}>
        <h2 className="title">경제를 가장<br />재미있게 보는 방법</h2>
        <div>
          <dl className={styles.stats}>
            <div><dt>구독자</dt><dd>{channel.subscribers}<small>명</small></dd></div>
            <div><dt>영상</dt><dd>{channel.videoCount}<small>개</small></dd></div>
            <div><dt>채널 시작</dt><dd>{channel.since.slice(0, 4)}<small>년</small></dd></div>
          </dl>
          <p className={styles.note}>{formatDate(channel.asOf)} 유튜브 표시 기준</p>
        </div>
      </section>

      <section id="programs" className={styles.programs}>
        <div className="wrap section">
          <h2 className="title">골라 보는 프로그램</h2>
          <ul className={styles.tiles}>
            {programs.map((p) => (
              <li key={p.playlistId}>
                <a href={playlistUrl(p.playlistId)} target="_blank" rel="noreferrer">
                  <span>{p.description}</span>
                  <h3>{p.name}</h3>
                </a>
              </li>
            ))}
          </ul>
        </div>
      </section>

      <section className="wrap section">
        <div className={styles.heading}>
          <h2 className="title">새로 올라온 영상</h2>
          <Link className="button" href="/videos">전체 영상</Link>
        </div>
        <div className={cards.grid}>
          {latest.map((v) => <VideoCard key={v.youtubeId} video={v} />)}
        </div>
      </section>

      {shorts.length > 0 && (
        <section className={`wrap ${styles.shorts}`}>
          <div className={styles.heading}>
            <h2 className="title">짧게 보는 쇼츠</h2>
            <Link className="button" href="/videos?type=shorts">쇼츠 더 보기</Link>
          </div>
          <div className={cards.shorts}>
            {shorts.map((v) => <VideoCard key={v.youtubeId} video={v} tall />)}
          </div>
        </section>
      )}

      <section id="contact" className="wrap">
        <div className={styles.contact}>
          <div>
            <h2 className="title">함께 만들<br />이야기가 있다면</h2>
            <p>광고, 협업, 출연 제안을 메일로 보내 주세요.</p>
            <a className={styles.mail} href={`mailto:${channel.contactEmail}`}>{channel.contactEmail}</a>
          </div>
          <Image src="/brand/moneycomics.jpg" alt="머니코믹스 로고" width={900} height={900} sizes="(max-width: 900px) 100vw, 45vw" />
        </div>
      </section>
    </>
  );
}
