"use client";

import { useEffect, useState } from "react";
import { type MessagePage, type Role, postJson } from "@/lib/api";
import { displayName, fullDate, shortDate } from "@/lib/format";
import { deleteForever, isGone, moveAway, patchCached, preloadDetails, useLoad } from "@/lib/useLoad";
import { BackIcon, ClipIcon, NextIcon, RefreshIcon, StarIcon } from "./icons";
import styles from "./MessageList.module.css";

type Props = {
  base: string;
  folderId: string;
  title: string;
  role: Role;
  path: string;
  q: string;
  tick: number;
  onOpen: (uid: number) => void;
  onPage: (page: number) => void;
  onChanged: () => void;
  onSettled: (tick: number) => void;
  onNotice: (message: string) => void;
};

export default function MessageList({ base, folderId, title, role, path, q, tick, onOpen, onPage, onChanged, onSettled, onNotice }: Props) {
  const { data, error, loading, settled } = useLoad<MessagePage>(path, tick, "stale");
  const [selected, setSelected] = useState<ReadonlySet<number>>(new Set());
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (settled !== undefined) onSettled(settled);
  }, [settled, onSettled]);

  // 누르자마자 열리도록 위쪽 메일의 본문을 미리 받는다. 못 받아도 열 때 다시 받는다.
  useEffect(() => {
    if (!data) return;
    const timer = setTimeout(() => preloadDetails(base, folderId, data.items.filter((m) => !isGone(base, folderId, m.uid))).catch(() => {}), 300);
    return () => clearTimeout(timer);
  }, [data, base, folderId]);

  const items = data?.items.filter((m) => !isGone(base, folderId, m.uid)) ?? [];
  const total = data ? data.total - (data.items.length - items.length) : 0;
  const uids = items.filter((m) => selected.has(m.uid)).map((m) => m.uid);
  const outgoing = role === "SENT" || role === "DRAFTS";
  const lastPage = data ? Math.max(1, Math.ceil(data.total / data.size)) : 1;

  /** 기다리지 않고 목록에서 먼저 뺀다. 실패하면 다시 나타난다. */
  function move(to: string, done: string) {
    const moving = moveAway(base, folderId, uids, to);
    setSelected(new Set());
    moving.then(() => onNotice(done), (e: Error) => onNotice(`옮기지 못했습니다. ${e.message}`)).finally(onChanged);
  }

  async function act(action: string, targets: number[], done?: string) {
    setBusy(true);
    try {
      if (action === "delete") await deleteForever(base, folderId, targets);
      else await postJson(`${base}/messages/${action}`, { folder: folderId, uids: targets });
      const change = action.startsWith("seen") ? { seen: action.endsWith("true") } : action.startsWith("flagged") ? { flagged: action.endsWith("true") } : null;
      if (change) targets.forEach((uid) => patchCached(base, folderId, uid, change));
      if (done) onNotice(done);
      if (targets === uids) setSelected(new Set());
      onChanged();
    } catch (e) {
      onNotice((e as Error).message);
    } finally {
      setBusy(false);
    }
  }

  function toggle(uid: number) {
    const next = new Set(selected);
    if (!next.delete(uid)) next.add(uid);
    setSelected(next);
  }

  return (
    <section>
      <div className={styles.top}>
        <h1>{q ? `‘${q}’ 검색 결과` : title}</h1>
        {data && <span>{total.toLocaleString("ko-KR")}통</span>}
      </div>
      <div className={styles.tools}>
        <input
          type="checkbox"
          aria-label="이 페이지 모두 선택"
          checked={items.length > 0 && uids.length === items.length}
          onChange={(e) => setSelected(new Set(e.target.checked ? items.map((m) => m.uid) : []))}
        />
        {uids.length > 0 ? (
          <>
            <button type="button" disabled={busy} onClick={() => act("seen?value=true", uids)}>읽음</button>
            <button type="button" disabled={busy} onClick={() => act("seen?value=false", uids)}>안 읽음</button>
            {(role === "JUNK" || role === "TRASH") && <button type="button" disabled={busy} onClick={() => move("INBOX", "받은편지함으로 옮겼습니다.")}>받은편지함으로</button>}
            {(role === "INBOX" || role === "OTHER") && <button type="button" disabled={busy} onClick={() => move("JUNK", "스팸함으로 옮겼습니다.")}>스팸</button>}
            {role === "TRASH" ? (
              <button type="button" disabled={busy} onClick={() => confirm(`${uids.length}통을 완전히 지울까요? 되돌릴 수 없습니다.`) && act("delete", uids, "완전히 지웠습니다.")}>완전히 삭제</button>
            ) : <button type="button" disabled={busy} onClick={() => move("TRASH", "휴지통으로 옮겼습니다.")}>삭제</button>}
          </>
        ) : <button type="button" className={styles.icon} aria-label="새로 고침" title="새로 고침" onClick={onChanged}><RefreshIcon /></button>}
      </div>
      {error && <p className={styles.message} role="alert">{error}</p>}
      {loading && <p className={styles.message}>불러오는 중입니다.</p>}
      {data && items.length === 0 && <p className={styles.message}>{q ? "찾는 메일이 없습니다." : "메일이 없습니다."}</p>}
      <ul className={styles.list}>
        {items.map((m) => (
          <li key={m.uid} className={m.seen ? undefined : styles.unread} data-selected={selected.has(m.uid) || undefined}>
            <input type="checkbox" aria-label={`${m.subject || "제목 없음"} 선택`} checked={selected.has(m.uid)} onChange={() => toggle(m.uid)} />
            <button type="button" className={styles.star} aria-label="중요 표시" aria-pressed={m.flagged} disabled={busy} onClick={() => act(`flagged?value=${!m.flagged}`, [m.uid])}><StarIcon filled={m.flagged} /></button>
            <button type="button" className={styles.open} onClick={() => onOpen(m.uid)}>
              <span className={styles.from}>{outgoing ? m.to.map(displayName).join(", ") || "(받는 사람 없음)" : displayName(m.from[0])}</span>
              <span className={styles.subject}>
                {!m.seen && <span className={styles.hidden}>안 읽음. </span>}
                {m.answered && <em>답장함</em>}
                {m.subject || "(제목 없음)"}
              </span>
              <span className={styles.clip}>{m.attached && <><ClipIcon /><span className={styles.hidden}>첨부파일 있음</span></>}</span>
              <time dateTime={m.date ?? undefined} title={fullDate(m.date)}>{shortDate(m.date)}</time>
            </button>
          </li>
        ))}
      </ul>
      {data && lastPage > 1 && (
        <div className={styles.pages}>
          <button type="button" aria-label="이전 페이지" disabled={data.page <= 1} onClick={() => onPage(data.page - 1)}><BackIcon /></button>
          <span>{data.page} / {lastPage}</span>
          <button type="button" aria-label="다음 페이지" disabled={data.page >= lastPage} onClick={() => onPage(data.page + 1)}><NextIcon /></button>
        </div>
      )}
    </section>
  );
}
