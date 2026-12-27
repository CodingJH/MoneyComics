"use client";

import { useState } from "react";
import type { DomainItem, DomainReport } from "@/lib/api";
import { useLoad } from "@/lib/useLoad";
import styles from "./DomainCheck.module.css";

const LABEL: Record<DomainItem["state"], string> = { OK: "정상", WARN: "확인 필요", MISSING: "설정 없음", ERROR: "조회 실패" };

export default function DomainCheck({ base }: { base: string }) {
  const [tick, setTick] = useState(0);
  const { data, error, loading } = useLoad<DomainReport>(`${base}/domain`, tick);

  return (
    <section className={styles.check}>
      <div className={styles.top}><h1>도메인 점검</h1><button type="button" onClick={() => setTick(tick + 1)}>다시 확인</button></div>
      <p className={styles.lead}>보낸 메일이 네이버, 다음, Gmail에서 스팸함으로 가지 않으려면 아래 설정이 모두 필요합니다.</p>
      {loading && <p>확인하는 중입니다.</p>}
      {error && <p role="alert">{error}</p>}
      {data && <p className={styles.server}><strong>{data.domain}</strong>발송 서버 {data.smtpHost}</p>}
      {data?.managed && <p>이 도메인은 메일 회사가 직접 관리하므로 따로 설정할 것이 없습니다.</p>}
      <ul>
        {data?.items.map((item) => (
          <li key={item.name}>
            <div className={styles.name}><h2>{item.name}</h2><span data-state={item.state}>{LABEL[item.state]}</span></div>
            <div>
              <p>{item.message}</p>
              <p className={styles.purpose}>{item.purpose}</p>
              {item.found.length > 0 && <dl><dt>현재 값</dt>{item.found.map((v) => <dd key={v}><code>{v}</code></dd>)}</dl>}
              {item.state !== "OK" && item.records.length > 0 && <dl><dt>등록할 값 (종류, 이름, 값)</dt>{item.records.map((v) => <dd key={v}><code>{v}</code></dd>)}</dl>}
            </div>
          </li>
        ))}
      </ul>
    </section>
  );
}
