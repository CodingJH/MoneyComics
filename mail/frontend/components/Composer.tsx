"use client";

import { type FormEvent, useEffect, useRef, useState } from "react";
import { type Account, api } from "@/lib/api";
import { fileSize } from "@/lib/format";
import { ClipIcon, CloseIcon } from "./icons";
import styles from "./Composer.module.css";

export type Draft = {
  account: Account;
  to: string;
  cc: string;
  subject: string;
  text: string;
  reply?: { folder: string; uid: number };
};
type Props = { draft: Draft; onClose: () => void; onSent: (message: string) => void };

const MAX_BYTES = 18 * 1024 * 1024 - 64 * 1024;

export default function Composer({ draft, onClose, onSent }: Props) {
  const [to, setTo] = useState(draft.to);
  const [cc, setCc] = useState(draft.cc);
  const [bcc, setBcc] = useState("");
  const [subject, setSubject] = useState(draft.subject);
  const [text, setText] = useState(draft.text);
  const [files, setFiles] = useState<File[]>([]);
  const [more, setMore] = useState(draft.cc !== "");
  const [error, setError] = useState("");
  const [sending, setSending] = useState(false);
  const toRef = useRef<HTMLInputElement>(null);
  const textRef = useRef<HTMLTextAreaElement>(null);

  const total = files.reduce((sum, f) => sum + f.size, 0);
  const dirty = files.length > 0 || bcc !== "" || to !== draft.to || cc !== draft.cc || subject !== draft.subject || text !== draft.text;

  useEffect(() => {
    if (draft.reply) {
      textRef.current?.focus();
      textRef.current?.setSelectionRange(0, 0);
    } else toRef.current?.focus();
  }, [draft]);

  useEffect(() => {
    if (!dirty) return;
    const warn = (e: BeforeUnloadEvent) => e.preventDefault();
    window.addEventListener("beforeunload", warn);
    return () => window.removeEventListener("beforeunload", warn);
  }, [dirty]);

  async function submit(e: FormEvent) {
    e.preventDefault();
    if (sending) return;
    if (total > MAX_BYTES) {
      setError("첨부파일은 모두 합쳐 18MB까지 보낼 수 있습니다.");
      return;
    }
    if (!subject.trim() && !confirm("제목 없이 보낼까요?")) return;
    const form = new FormData();
    Object.entries({ to, cc, bcc, subject, text }).forEach(([k, v]) => form.append(k, v));
    files.forEach((f) => form.append("files", f));
    if (draft.reply) {
      form.append("replyFolder", draft.reply.folder);
      form.append("replyUid", String(draft.reply.uid));
    }
    setSending(true);
    setError("");
    try {
      const { savedToSent } = await api<{ savedToSent: boolean }>(`/api/accounts/${draft.account.id}/send`, { method: "POST", body: form });
      onSent(savedToSent ? "메일을 보냈습니다." : "메일은 보냈지만 보낸편지함에 저장하지 못했습니다.");
    } catch (err) {
      setError((err as Error).message);
      setSending(false);
    }
  }

  return (
    <form className={styles.composer} aria-label={draft.reply ? "답장 쓰기" : "메일 쓰기"} onSubmit={submit}>
      <div className={styles.head}>
        <strong>{draft.reply ? "답장" : "새 메일"}</strong>
        <span>{draft.account.address}</span>
        <button type="button" aria-label="닫기" disabled={sending} onClick={() => (!dirty || confirm("쓰던 내용을 버리고 닫을까요?")) && onClose()}><CloseIcon /></button>
      </div>
      <div className={styles.row}>
        <label htmlFor="mail-to">받는 사람</label>
        <input id="mail-to" ref={toRef} value={to} onChange={(e) => setTo(e.target.value)} placeholder="여러 명은 쉼표로 구분" autoComplete="off" required />
        {!more && <button type="button" onClick={() => setMore(true)}>참조</button>}
      </div>
      {more && (
        <>
          <div className={styles.row}><label htmlFor="mail-cc">참조</label><input id="mail-cc" value={cc} onChange={(e) => setCc(e.target.value)} autoComplete="off" /></div>
          <div className={styles.row}><label htmlFor="mail-bcc">숨은 참조</label><input id="mail-bcc" value={bcc} onChange={(e) => setBcc(e.target.value)} autoComplete="off" /></div>
        </>
      )}
      <div className={styles.row}><label htmlFor="mail-subject">제목</label><input id="mail-subject" value={subject} onChange={(e) => setSubject(e.target.value)} autoComplete="off" /></div>
      <textarea ref={textRef} aria-label="내용" value={text} onChange={(e) => setText(e.target.value)} />
      {files.length > 0 && (
        <ul className={styles.files}>
          {files.map((f, i) => (
            <li key={`${f.name}:${i}`}>{f.name} <span>{fileSize(f.size)}</span><button type="button" aria-label={`${f.name} 빼기`} onClick={() => setFiles(files.filter((_, n) => n !== i))}><CloseIcon size={16} /></button></li>
          ))}
        </ul>
      )}
      {error && <p className={styles.error} role="alert">{error}</p>}
      <div className={styles.foot}>
        <button type="submit" disabled={sending}>{sending ? "보내는 중" : "보내기"}</button>
        <label className={styles.attach}>
          <ClipIcon size={20} />파일 첨부
          <input
            type="file"
            multiple
            onChange={(e) => {
              setFiles([...files, ...(e.target.files ?? [])]);
              e.target.value = "";
            }}
          />
        </label>
        {total > 0 && <span>{fileSize(total)} / 18MB</span>}
      </div>
    </form>
  );
}
