"use client";

import { useEffect, useState } from "react";
import type { LoginState } from "@/lib/api";
import styles from "./LoginError.module.css";

const COOLDOWN_SECONDS = 60;

type Props = { login: LoginState; message: string; onRetry: () => Promise<void> };

/** 로그인 실패 안내. 자동 시도가 모두 실패해야 "다시 시도"를 누를 수 있고, 한 번 누르면 1분 동안 다시 누를 수 없다. */
export default function LoginError({ login, message, onRetry }: Props) {
  const [time, setTime] = useState(() => ({ now: Date.now(), end: Date.now() + login.retryAfterSeconds * 1000 }));
  const [busy, setBusy] = useState(false);
  const left = Math.max(0, Math.ceil((time.end - time.now) / 1000));
  const waiting = left > 0;

  function wait(seconds: number) {
    setTime({ now: Date.now(), end: Date.now() + seconds * 1000 });
  }

  // 남은 시간은 백엔드가 알려 준 값에 맞춘다. 새로 고치거나 다른 탭에서 눌렀어도 똑같이 기다린다.
  useEffect(() => wait(login.retryAfterSeconds), [login]);

  useEffect(() => {
    if (!waiting) return;
    const timer = setInterval(() => setTime((t) => ({ ...t, now: Date.now() })), 500);
    return () => clearInterval(timer);
  }, [waiting]);

  async function retry() {
    setBusy(true);
    wait(COOLDOWN_SECONDS);
    await onRetry();
    setBusy(false);
  }

  return (
    <section className={styles.box}>
      <div role="alert">
        <p>{message}</p>
        <p>
          {login.locked
            ? "자동 접속을 멈췄습니다. 설정을 확인한 뒤 다시 시도를 눌러 주세요."
            : `1분 간격으로 ${login.maxFailures}번까지 자동으로 접속합니다. (${login.failures}번 실패)`}
        </p>
      </div>
      <button type="button" disabled={!login.locked || busy || waiting} onClick={retry}>
        {busy ? "접속하는 중" : login.locked && waiting ? `다시 시도 (${left}초 뒤)` : "다시 시도"}
      </button>
    </section>
  );
}
