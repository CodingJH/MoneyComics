"use client";

import Image from "next/image";
import { useSearchParams } from "next/navigation";
import { useCallback, useEffect, useState } from "react";
import { type Account, type Folder, type Role, ApiError, api } from "@/lib/api";
import { listPath, preload, useLoad } from "@/lib/useLoad";
import Composer, { type Draft } from "./Composer";
import DomainCheck from "./DomainCheck";
import LoginError from "./LoginError";
import MessageList from "./MessageList";
import Reader from "./Reader";
import { DraftIcon, FolderIcon, InboxIcon, JunkIcon, PenIcon, SearchIcon, SentIcon, ShieldIcon, TrashIcon } from "./icons";
import styles from "./MailApp.module.css";

const ICONS: Record<Role, typeof InboxIcon> = {
  INBOX: InboxIcon, SENT: SentIcon, DRAFTS: DraftIcon, JUNK: JunkIcon, TRASH: TrashIcon, OTHER: FolderIcon,
};
const REFRESH_MS = 60_000;
const RECONNECT_MS = 10_000;
const PRELOAD_DELAY_MS = 1_500;
const PRELOADED: Role[] = ["INBOX", "SENT", "JUNK", "TRASH", "DRAFTS"];

/** 지금 보는 편지함과 메일은 주소창에 남겨, 뒤로 가기와 새로 고침이 그대로 되게 한다. */
function go(values: Record<string, string>) {
  window.history.pushState(null, "", `?${new URLSearchParams(values)}`);
  window.scrollTo(0, 0);
}

export default function MailApp() {
  const params = useSearchParams();
  const [tick, setTick] = useState(0);
  const [foldersTick, setFoldersTick] = useState(-1);
  const [draft, setDraft] = useState<(Draft & { key: number }) | null>(null);
  const [notice, setNotice] = useState("");
  const refresh = useCallback(() => setTick((t) => t + 1), []);

  const settle = useCallback((done: number) => setFoldersTick((old) => Math.max(old, done)), []);

  const accounts = useLoad<Account[]>("/api/accounts");
  const account = accounts.data?.find((a) => String(a.id) === (params.get("a") ?? "0")) ?? accounts.data?.[0];
  const base = account ? `/api/accounts/${account.id}` : null;
  const folders = useLoad<Folder[]>(base && foldersTick >= 0 ? `${base}/folders` : null, foldersTick, "stale");
  const loginFailed = folders.login !== undefined && !folders.data;
  const loginLocked = folders.login?.locked ?? false;

  const folderId = params.get("folder") ?? "INBOX";
  const q = params.get("q") ?? "";
  const page = Math.max(1, Number(params.get("page")) || 1);
  const uid = params.get("uid");
  const domainView = params.get("view") === "domain";
  const folder = folders.data?.find((f) => f.id === folderId);
  const a = String(account?.id ?? 0);
  const listParams = { a, folder: folderId, ...(q && { q }), ...(page > 1 && { page: String(page) }) };

  // 메일 서버는 한 번에 하나씩 처리한다. 메일 목록이 있는 화면에서는 목록을 먼저 받고, 그다음에 편지함 정보를 받는다.
  const listVisible = !domainView && !uid && !loginFailed;
  useEffect(() => {
    if (!listVisible) settle(tick);
  }, [listVisible, tick, settle]);

  // 로그인이 계속 실패해 잠기면 자동 확인을 멈춘다. "다시 시도"로 로그인되면 다시 시작한다.
  useEffect(() => {
    if (loginLocked) return;
    const timer = setInterval(() => document.visibilityState === "visible" && refresh(), REFRESH_MS);
    return () => clearInterval(timer);
  }, [refresh, loginLocked]);

  // 새 메일이 오면 백엔드가 바로 알려 준다. 위의 1분마다 확인은 이 연결이 끊겼을 때를 대비한 것이다.
  const ready = folders.data !== undefined && !folders.login;
  useEffect(() => {
    if (!base || !ready) return;
    let source: EventSource;
    let timer: ReturnType<typeof setTimeout> | undefined;
    const connect = () => {
      source = new EventSource(`${base}/events`);
      source.addEventListener("new-mail", refresh);
      source.addEventListener("changed", refresh);
      source.addEventListener("not-saved", () => setNotice("메일은 보냈지만 보낸편지함에 저장하지 못했습니다."));
      source.onerror = () => {
        // 잠깐 끊긴 것은 브라우저가 스스로 다시 잇는다. 포기했을 때만 새로 연결한다.
        if (source.readyState === EventSource.CLOSED) timer = setTimeout(connect, RECONNECT_MS);
      };
    };
    connect();
    return () => {
      source.close();
      clearTimeout(timer);
    };
  }, [base, ready, refresh]);

  // 지금 보는 화면을 먼저 받은 뒤, 나머지 편지함을 하나씩 미리 받아 둔다.
  const ids = PRELOADED.flatMap((role) => folders.data?.filter((f) => f.role === role).map((f) => f.id) ?? []).join("\n");
  useEffect(() => {
    if (!base || !ids || loginLocked) return;
    let stopped = false;
    const timer = setTimeout(async () => {
      try {
        for (const id of ids.split("\n")) {
          if (stopped) return;
          await preload(listPath(base, id));
        }
      } catch {
        // 미리 받지 못해도 편지함을 열 때 다시 받는다.
      }
    }, PRELOAD_DELAY_MS);
    return () => {
      stopped = true;
      clearTimeout(timer);
    };
  }, [base, ids, loginLocked]);

  useEffect(() => {
    if (!notice) return;
    const timer = setTimeout(() => setNotice(""), 5000);
    return () => clearTimeout(timer);
  }, [notice]);

  async function retryLogin() {
    try {
      await api(`${base}/login`, { method: "POST" });
    } catch (e) {
      if (!(e instanceof ApiError && e.login)) setNotice((e as Error).message);
    }
    refresh();
  }

  function compose(next: Omit<Draft, "account">) {
    if (!account) return;
    if (draft) {
      setNotice("쓰고 있는 메일이 있습니다. 먼저 보내거나 닫아 주세요.");
      return;
    }
    setDraft({ ...next, account, key: Date.now() });
  }

  if (accounts.error) return <p className={styles.full} role="alert">{accounts.error}</p>;
  if (!accounts.data) return <p className={styles.full}>불러오는 중입니다.</p>;
  if (!account || !base) return <p className={styles.full}>등록된 메일 계정이 없습니다. mail 폴더에서 start.cmd reset을 실행해 계정을 입력해 주세요.</p>;

  return (
    <div className={styles.app}>
      <header className={styles.header}>
        <a className={styles.logo} href="/"><Image src="/brand/logo.svg" alt="머니코믹스" width={152} height={34} loading="eager" /><span>메일</span></a>
        <form
          key={`${folderId}:${q}`}
          className={styles.search}
          role="search"
          onSubmit={(e) => {
            e.preventDefault();
            const value = String(new FormData(e.currentTarget).get("q")).trim();
            go({ a, folder: folderId, ...(value && { q: value }) });
          }}
        >
          <input type="search" name="q" defaultValue={q} placeholder="이 편지함에서 검색" aria-label="메일 검색" />
          <button type="submit" aria-label="검색"><SearchIcon /></button>
        </form>
        {accounts.data.length > 1 ? (
          <select className={styles.account} aria-label="메일 계정" value={a} onChange={(e) => go({ a: e.target.value, folder: "INBOX" })}>
            {accounts.data.map((x) => <option key={x.id} value={x.id}>{x.address}</option>)}
          </select>
        ) : <span className={styles.address}>{account.address}</span>}
      </header>

      <nav className={styles.side} aria-label="편지함">
        <button type="button" className={styles.write} onClick={() => compose({ to: "", cc: "", subject: "", text: "" })}><PenIcon />메일 쓰기</button>
        <ul>
          {folders.data?.map((f) => {
            const Icon = ICONS[f.role];
            return (
              <li key={f.id}>
                <button type="button" aria-current={!domainView && f.id === folderId ? "page" : undefined} onClick={() => go({ a, folder: f.id })}>
                  <Icon /><span>{f.label}</span>{f.unread > 0 && <b aria-label={`안 읽은 메일 ${f.unread}통`}>{f.unread}</b>}
                </button>
              </li>
            );
          })}
          <li className={styles.divided}>
            <button type="button" aria-current={domainView ? "page" : undefined} onClick={() => go({ a, view: "domain" })}><ShieldIcon /><span>도메인 점검</span></button>
          </li>
        </ul>
      </nav>

      <main className={styles.main}>
        {folders.error && !domainView && (folders.login
          ? <LoginError key={a} login={folders.login} message={folders.error} onRetry={retryLogin} />
          : <p className={styles.error} role="alert">{folders.error}</p>)}
        {domainView ? <DomainCheck base={base} /> : loginFailed ? null : uid ? (
          <Reader
            key={`${a}:${folderId}:${uid}`}
            base={base}
            account={account}
            folderId={folderId}
            role={folder?.role ?? "OTHER"}
            uid={Number(uid)}
            onBack={() => go(listParams)}
            onChanged={refresh}
            onCompose={compose}
            onNotice={setNotice}
          />
        ) : (
          <MessageList
            key={`${a}:${folderId}:${q}:${page}`}
            base={base}
            folderId={folderId}
            title={folder?.label ?? (folderId === "INBOX" ? "받은편지함" : "편지함")}
            role={folder?.role ?? (folderId === "INBOX" ? "INBOX" : "OTHER")}
            path={listPath(base, folderId, q, page)}
            q={q}
            tick={tick}
            onOpen={(id) => go({ ...listParams, uid: String(id) })}
            onPage={(p) => go({ ...listParams, page: String(p) })}
            onChanged={refresh}
            onSettled={settle}
            onNotice={setNotice}
          />
        )}
      </main>

      {draft && (
        <Composer
          key={draft.key}
          draft={draft}
          onClose={() => setDraft(null)}
          onSent={(message) => {
            setDraft(null);
            setNotice(message);
          }}
        />
      )}
      <div className={styles.notice} role="status">{notice && <p>{notice}</p>}</div>
    </div>
  );
}
