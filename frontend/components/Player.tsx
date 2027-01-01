"use client";

import Image from "next/image";
import { useRouter } from "next/navigation";
import { useCallback, useEffect, useRef, useState } from "react";
import {
  ENDED, isAutoNext, loadYouTubeApi, onSeek, PAUSED, PLAYER_HOST, PLAYING, savedPosition, savePosition, type YouTubePlayer,
} from "@/lib/playback";
import { formatDuration, watchUrl } from "@/lib/site";
import { PlayIcon } from "./icons";
import styles from "./Player.module.css";

type Props = { id: string; title: string; thumb: string; tall?: boolean; autoStart?: boolean; next?: { href: string; title: string } };
type Notice = { kind: "resumed"; at: number } | { kind: "next"; left: number } | { kind: "error" };

const WAIT = 8;

/**
 * autoStart: 사이트에서 영상을 눌러 들어오면 바로 재생한다. 없으면 누를 때까지 썸네일을 보여 준다.
 * 주소로 직접 들어온 경우에는 브라우저가 소리 나는 자동 재생을 막으므로 썸네일을 먼저 보여 준다.
 * 안내는 유튜브 약관에 맞게 영상 위를 가리지 않고 영상 아래에 보여 준다.
 */
export default function Player({ id, title, thumb, tall = false, autoStart = false, next }: Props) {
  const router = useRouter();
  const [start, setStart] = useState<number | null>(null);
  const [notice, setNotice] = useState<Notice | null>(null);
  const box = useRef<HTMLElement | null>(null);
  const frame = useRef<HTMLIFrameElement>(null);
  const player = useRef<YouTubePlayer | null>(null);
  const pending = useRef<number | null>(null);
  const playing = start !== null;
  const hasNext = !!next;

  const begin = useCallback(() => {
    const at = tall ? 0 : savedPosition(id);
    setStart(at);
    if (at) setNotice({ kind: "resumed", at });
  }, [id, tall]);

  useEffect(() => { if (autoStart && navigator.userActivation?.hasBeenActive) begin(); }, [autoStart, begin]);

  const seek = useCallback((seconds: number) => {
    setNotice(null);
    if (!player.current) { pending.current = seconds; return; }
    player.current.seekTo(seconds, true);
    player.current.playVideo();
  }, []);

  useEffect(() => onSeek((seconds) => {
    box.current?.scrollIntoView({ block: "nearest" });
    if (playing) seek(seconds);
    else setStart(seconds);
  }), [playing, seek]);

  useEffect(() => {
    if (!playing || !frame.current) return;
    const element = frame.current;
    let alive = true;
    let timer: ReturnType<typeof setInterval> | undefined;
    const save = () => { if (!tall && player.current) savePosition(id, player.current.getCurrentTime(), player.current.getDuration()); };
    const stop = () => { clearInterval(timer); timer = undefined; };

    loadYouTubeApi().then((YT) => {
      if (!alive) return;
      const created = new YT.Player(element, {
        host: PLAYER_HOST,
        events: {
          onReady: () => {
            if (!alive) return;
            player.current = created;
            if (pending.current !== null) { seek(pending.current); pending.current = null; }
          },
          onStateChange: ({ data }) => {
            if (!alive) return;
            if (data === PLAYING) {
              timer ??= setInterval(save, 5000);
              setNotice((old) => (old?.kind === "next" ? null : old));
            } else if (data === PAUSED) { stop(); save(); }
            else if (data === ENDED) {
              stop();
              save();
              if (hasNext && isAutoNext()) setNotice({ kind: "next", left: WAIT });
            }
          },
          onError: () => { if (alive) setNotice({ kind: "error" }); },
        },
      });
    }).catch(() => { /* 제어 기능 없이도 영상은 재생된다. */ });

    // 플레이어 화면(iframe)은 React가 지우므로 여기서는 연결만 끊는다.
    return () => {
      alive = false;
      stop();
      try { save(); } catch { /* 이미 닫힌 플레이어 */ }
      player.current = null;
    };
  }, [playing, id, tall, hasNext, seek]);

  const nextHref = next?.href;
  useEffect(() => {
    if (!notice || notice.kind === "error") return;
    if (notice.kind === "resumed") {
      const timer = setTimeout(() => setNotice(null), 10000);
      return () => clearTimeout(timer);
    }
    const timer = setTimeout(() => {
      if (!nextHref || !isAutoNext()) setNotice(null);
      else if (notice.left > 1) setNotice({ kind: "next", left: notice.left - 1 });
      else router.push(nextHref);
    }, 1000);
    return () => clearTimeout(timer);
  }, [notice, nextHref, router]);

  const className = tall ? `${styles.player} ${styles.tall}` : styles.player;
  return (
    <>
      {playing ? (
        <div ref={(e) => { box.current = e; }} className={className}>
          <iframe
            ref={frame}
            src={`${PLAYER_HOST}/embed/${id}?autoplay=1&playsinline=1&rel=0&enablejsapi=1&origin=${encodeURIComponent(window.location.origin)}${start ? `&start=${start}` : ""}`}
            title={title}
            allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share"
            referrerPolicy="strict-origin-when-cross-origin"
            allowFullScreen
          />
        </div>
      ) : (
        <button ref={(e) => { box.current = e; }} type="button" className={className} onClick={begin} aria-label={`${title} 재생`}>
          <Image src={thumb} alt="" fill preload sizes="(max-width: 1000px) 100vw, 75vw" />
          <span className={styles.play}><PlayIcon size={38} /></span>
        </button>
      )}
      {notice && (
        <div className={styles.notice} role="status">
          {notice.kind === "resumed" && (
            <><p>{formatDuration(notice.at)}부터 이어서 재생합니다.</p><button type="button" onClick={() => seek(0)}>처음부터</button></>
          )}
          {notice.kind === "next" && next && (
            <>
              <p><span aria-hidden="true">{notice.left}초 뒤 </span>다음 영상: {next.title}</p>
              <button type="button" onClick={() => setNotice(null)}>취소</button>
              <button type="button" className={styles.go} onClick={() => router.push(next.href)}>바로 보기</button>
            </>
          )}
          {notice.kind === "error" && (
            <><p>영상을 재생하지 못했습니다.</p><a href={watchUrl(id)} target="_blank" rel="noreferrer">유튜브에서 열기</a></>
          )}
        </div>
      )}
    </>
  );
}
