import type { Metadata } from "next";
import Image from "next/image";
import Link from "next/link";
import { connection } from "next/server";
import LinkPending from "@/components/LinkPending";
import Player from "@/components/Player";
import Shelf from "@/components/Shelf";
import VideoCard from "@/components/VideoCard";
import cards from "@/components/VideoCard.module.css";
import { ExternalIcon, PlayIcon, PlaylistIcon } from "@/components/icons";
import { getChannel, getPrograms, getVideos } from "@/lib/api";
import { formatViews, SUBSCRIBE_URL, thumbUrl, timeAgo, videoPath } from "@/lib/site";
import { findThumb } from "@/lib/thumb";
import styles from "./page.module.css";

export const metadata: Metadata = { title: { absolute: "머니코믹스 | 실컷 웃다보면 이해되는 경제" } };

export default async function Home() {
  await connection();
  const [channel, programs, videos, shorts, lives, popular] = await Promise.all([
    getChannel(),
    getPrograms(),
    getVideos({ type: "VIDEO", size: 9 }),
    getVideos({ type: "SHORTS", size: 12 }),
    getVideos({ type: "LIVE", size: 4 }),
    getVideos({ type: "VIDEO", sort: "POPULAR", size: 8 }),
  ]);
  const [featured, ...latest] = videos.items;

  return (
    <>
      <section className={`wrap ${styles.hero}`}>
        <div className={styles.intro}>
          <h1>실컷 웃다보면 이해되는 <mark>경제</mark></h1>
          <p className={styles.lead}>주식 시황부터 직장인 이야기까지, 어려운 돈 이야기를 예능처럼 풀어내는 유튜브 채널입니다.</p>
          <div className={styles.channel}>
            <Image src="/brand/moneycomics.jpg" alt="" width={56} height={56} />
            <p>
              <strong>{channel.name}</strong>
              <span>구독자 {channel.subscribers}명 · 동영상 {channel.videoCount}개</span>
            </p>
          </div>
          <div className={styles.actions}>
            <a className="button red" href={SUBSCRIBE_URL} target="_blank" rel="noreferrer">유튜브에서 구독<ExternalIcon /></a>
            <Link className="button" href="/videos">전체 영상</Link>
          </div>
        </div>
        {featured && (
          <div className={styles.featured}>
            <Player key={featured.youtubeId} id={featured.youtubeId} title={featured.title} thumb={await findThumb(featured)} />
            <Link href={videoPath(featured.youtubeId)}>
              <strong>{featured.title}</strong>
              <span>최신 영상 · 조회수 {formatViews(featured.views)} · {timeAgo(featured.publishedAt)}</span>
              <LinkPending />
            </Link>
          </div>
        )}
      </section>

      <section className="wrap section">
        <div className="heading">
          <h2 className="title">새로 올라온 영상</h2>
          <Link className="more" href="/videos?type=video">더 보기</Link>
        </div>
        <div className={cards.four}>{latest.map((v) => <VideoCard key={v.youtubeId} video={v} />)}</div>
      </section>

      {shorts.items.length > 0 && (
        <section className="wrap section">
          <div className="heading">
            <h2 className="title">쇼츠</h2>
            <Link className="more" href="/videos?type=shorts">더 보기</Link>
          </div>
          <Shelf label="쇼츠">{shorts.items.map((v) => <VideoCard key={v.youtubeId} video={v} layout="tall" />)}</Shelf>
        </section>
      )}

      <section id="programs" className={styles.programs}>
        <div className="wrap">
          <div className="heading"><h2 className="title">프로그램</h2></div>
          <ul>
            {programs.map((p) => (
              <li key={p.playlistId}>
                {p.coverVideoId && (
                  <Link className={styles.cover} href={videoPath(p.coverVideoId, p.playlistId)} aria-label={`${p.name} 모두 재생`}>
                    <Image src={thumbUrl(p.coverVideoId)} alt="" fill sizes="(max-width: 640px) 50vw, 560px" />
                    <span className={styles.playAll}><PlayIcon size={20} />모두 재생</span>
                    <LinkPending />
                  </Link>
                )}
                <Link className={styles.program} href={`/videos?program=${p.playlistId}`}>
                  <strong>{p.name}</strong>
                  <span>{p.description}</span>
                  <span className={styles.all}><PlaylistIcon size={18} />전체 목록</span>
                  <LinkPending />
                </Link>
              </li>
            ))}
          </ul>
        </div>
      </section>

      <section className="wrap section">
        <div className="heading">
          <h2 className="title">많이 본 영상</h2>
          <Link className="more" href="/videos?type=video&sort=popular">더 보기</Link>
        </div>
        <div className={cards.four}>{popular.items.map((v) => <VideoCard key={v.youtubeId} video={v} />)}</div>
      </section>

      {lives.items.length > 0 && (
        <section className="wrap section">
          <div className="heading">
            <h2 className="title">라이브 다시보기</h2>
            <Link className="more" href="/videos?type=live">더 보기</Link>
          </div>
          <div className={cards.four}>{lives.items.map((v) => <VideoCard key={v.youtubeId} video={v} />)}</div>
        </section>
      )}

      <section id="contact" className="wrap section">
        <div className={styles.contact}>
          <div>
            <h2 className="title">함께 만들 이야기가 있다면</h2>
            <p>광고, 협업, 출연 제안을 메일로 보내 주세요.</p>
          </div>
          <a href={`mailto:${channel.contactEmail}`}>{channel.contactEmail}</a>
        </div>
      </section>
    </>
  );
}
