"use client";

import { useEffect, useRef, useState } from "react";
import { type Account, type Detail, type Person, type Role, postJson, query } from "@/lib/api";
import { fullDate, personInput, personText } from "@/lib/format";
import { deleteForever, detailPath, moveAway, patchCached, useLoad } from "@/lib/useLoad";
import type { Draft } from "./Composer";
import { BackIcon, ClipIcon } from "./icons";
import styles from "./Reader.module.css";

type Props = {
  base: string;
  account: Account;
  folderId: string;
  role: Role;
  uid: number;
  onBack: () => void;
  onChanged: () => void;
  onCompose: (draft: Omit<Draft, "account">) => void;
  onNotice: (message: string) => void;
};

export default function Reader({ base, account, folderId, role, uid, onBack, onChanged, onCompose, onNotice }: Props) {
  const { data, error, loading } = useLoad<Detail>(detailPath(base, folderId, uid), 0, "forever");
  const [images, setImages] = useState(false);
  const [busy, setBusy] = useState(false);

  const unread = data?.summary.seen === false;
  useEffect(() => {
    if (!unread) return;
    // 읽음 표시는 실패해도 메일을 읽는 데 지장이 없다.
    postJson(`${base}/messages/seen?value=true`, { folder: folderId, uids: [uid] }).then(() => {
      patchCached(base, folderId, uid, { seen: true });
      onChanged();
    }, () => {});
  }, [unread, base, folderId, uid, onChanged]);

  /** 기다리지 않고 목록으로 돌아간다. 실패하면 메일이 목록에 다시 나타난다. */
  function move(to: string, done: string) {
    const moving = moveAway(base, folderId, [uid], to);
    onBack();
    moving.then(() => onNotice(done), (e: Error) => onNotice(`옮기지 못했습니다. ${e.message}`)).finally(onChanged);
  }

  async function erase() {
    setBusy(true);
    try {
      await deleteForever(base, folderId, [uid]);
      onNotice("완전히 지웠습니다.");
      onChanged();
      onBack();
    } catch (e) {
      onNotice((e as Error).message);
      setBusy(false);
    }
  }

  function reply(all: boolean) {
    if (!data) return;
    const { summary } = data;
    const mine = (p: Person) => p.address.toLowerCase() === account.address;
    const sentByMe = summary.from.some(mine);
    const to = sentByMe ? summary.to : data.replyTo.length ? data.replyTo : summary.from;
    const known = new Set(to.map((p) => p.address.toLowerCase()));
    const others = [...(sentByMe ? [] : summary.to), ...data.cc].filter((p) => !mine(p) && !known.has(p.address.toLowerCase()));
    const quoted = (data.text || plainText(data.html)).trim().split(/\r?\n/).map((line) => `> ${line}`).join("\n");
    onCompose({
      to: to.map(personInput).join(", "),
      cc: all ? others.map(personInput).join(", ") : "",
      subject: /^re:/i.test(summary.subject) ? summary.subject : `Re: ${summary.subject}`,
      text: `\n\n${fullDate(summary.date)}, ${summary.from.map(personText).join(", ")} 작성:\n${quoted}`,
      reply: { folder: folderId, uid },
    });
  }

  const back = <button type="button" onClick={onBack}><BackIcon />목록</button>;
  if (!data) return <section><div className={styles.tools}>{back}</div>{loading ? <p>불러오는 중입니다.</p> : <p role="alert">{error}</p>}</section>;

  const { summary, attachments } = data;
  const fileUrl = (index: number) => `${base}/messages/${uid}/attachments/${index}?${query({ folder: folderId })}`;
  const files = attachments.filter((f) => !(f.contentId && data.html.includes(`cid:${f.contentId}`)));
  const people = [["받는 사람", summary.to], ["참조", data.cc]] as const;

  return (
    <article>
      <div className={styles.tools}>
        {back}
        <button type="button" onClick={() => reply(false)}>답장</button>
        {summary.to.length + data.cc.length > 1 && <button type="button" onClick={() => reply(true)}>전체 답장</button>}
        {(role === "JUNK" || role === "TRASH") && <button type="button" disabled={busy} onClick={() => move("INBOX", "받은편지함으로 옮겼습니다.")}>받은편지함으로</button>}
        {role === "TRASH" ? (
          <button type="button" disabled={busy} onClick={() => confirm("이 메일을 완전히 지울까요? 되돌릴 수 없습니다.") && erase()}>완전히 삭제</button>
        ) : <button type="button" disabled={busy} onClick={() => move("TRASH", "휴지통으로 옮겼습니다.")}>삭제</button>}
      </div>
      <h1 className={styles.subject}>{summary.subject || "(제목 없음)"}</h1>
      <div className={styles.meta}>
        <p><strong>{summary.from.map(personText).join(", ") || "(보낸 사람 없음)"}</strong><time dateTime={summary.date ?? undefined}>{fullDate(summary.date)}</time></p>
        {people.map(([label, list]) => list.length > 0 && <p key={label}><span>{label}</span>{list.map(personText).join(", ")}</p>)}
      </div>
      {files.length > 0 && (
        <ul className={styles.files} aria-label="첨부파일">
          {files.map((f) => <li key={f.index}><a href={fileUrl(f.index)} download={f.name}><ClipIcon /><span>{f.name}</span></a></li>)}
        </ul>
      )}
      {data.html ? (
        <>
          {!images && hasRemoteImages(data.html) && (
            <p className={styles.blocked}>메일을 열었다는 사실이 보낸 사람에게 전해지지 않도록 외부 그림을 막았습니다.<button type="button" onClick={() => setImages(true)}>그림 보기</button></p>
          )}
          <HtmlBody html={attachments.reduce((html, f) => (f.contentId ? html.replaceAll(`cid:${f.contentId}`, fileUrl(f.index)) : html), data.html)} images={images} />
        </>
      ) : <pre className={styles.text}>{data.text || "(내용 없음)"}</pre>}
    </article>
  );
}

const hasRemoteImages = (html: string) => /(?:src|srcset|background)\s*=\s*["']?\s*(?:https?:)?\/\/|url\(\s*["']?(?:https?:)?\/\//i.test(html);

function plainText(html: string) {
  const doc = new DOMParser().parseFromString(html.replace(/<br\s*\/?>|<\/(?:p|div|tr|li|h\d)>/gi, "$&\n"), "text/html");
  doc.querySelectorAll("style, script, title").forEach((e) => e.remove());
  return (doc.body.textContent ?? "").replace(/[ \t]+/g, " ").replace(/\n\s*\n\s*/g, "\n\n");
}

/** 메일 본문은 스크립트가 실행되지 않는 별도 프레임에 가두고, 외부 자료는 허락한 그림만 읽게 한다. */
function HtmlBody({ html, images }: { html: string; images: boolean }) {
  const ref = useRef<HTMLIFrameElement>(null);
  const observer = useRef<ResizeObserver>(null);
  useEffect(() => () => observer.current?.disconnect(), []);

  const origin = window.location.origin;
  const csp = `default-src 'none'; img-src data: ${origin}${images ? " https: http:" : ""}; style-src 'unsafe-inline'`;
  const doc = `<!DOCTYPE html><html lang="ko"><head><meta charset="utf-8"><meta http-equiv="Content-Security-Policy" content="${csp}">`
    + `<meta name="referrer" content="no-referrer"><base target="_blank">`
    + `<style>html{overflow-y:hidden}body{margin:0;font:16px/1.7 "Apple SD Gothic Neo","Malgun Gothic",sans-serif;color:#0c110d;overflow-wrap:anywhere}img{max-width:100%}</style></head><body>${html}</body></html>`;

  function fit() {
    const frame = ref.current;
    const root = frame?.contentDocument?.documentElement;
    if (!frame || !root) return;
    const resize = () => {
      frame.style.height = `${Math.ceil(root.getBoundingClientRect().height) + 20}px`;
    };
    resize();
    observer.current?.disconnect();
    observer.current = new ResizeObserver(resize);
    observer.current.observe(root);
  }

  return <iframe ref={ref} className={styles.frame} title="메일 본문" sandbox="allow-same-origin allow-popups allow-popups-to-escape-sandbox" srcDoc={doc} onLoad={fit} />;
}
