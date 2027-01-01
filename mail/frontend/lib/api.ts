export type Account = { id: number; address: string; name: string };
export type Role = "INBOX" | "SENT" | "DRAFTS" | "JUNK" | "TRASH" | "OTHER";
export type Folder = { id: string; label: string; role: Role; unread: number };
export type Person = { name: string; address: string };
export type Summary = {
  uid: number;
  subject: string;
  from: Person[];
  to: Person[];
  date: string | null;
  seen: boolean;
  flagged: boolean;
  answered: boolean;
  attached: boolean;
};
export type MessagePage = { items: Summary[]; total: number; page: number; size: number };
export type Attachment = { index: number; name: string; type: string; size: number; contentId: string | null };
export type Detail = { summary: Summary; cc: Person[]; replyTo: Person[]; text: string; html: string; attachments: Attachment[] };
export type DomainItem = {
  name: string;
  purpose: string;
  state: "OK" | "WARN" | "MISSING" | "ERROR";
  message: string;
  found: string[];
  records: string[];
};
export type DomainReport = { domain: string; managed: boolean; smtpHost: string; items: DomainItem[] };

/** 메일 서버 로그인에 실패했을 때 백엔드가 알려 주는 상태. locked면 자동 접속을 멈춘 것이다. */
export type LoginState = { failures: number; maxFailures: number; locked: boolean; retryAfterSeconds: number };

export class ApiError extends Error {
  constructor(message: string, readonly login?: LoginState) {
    super(message);
  }
}

/** 실패하면 백엔드가 알려 준 이유를 담아 오류를 던진다. */
export async function api<T>(path: string, init?: RequestInit): Promise<T> {
  let response: Response;
  try {
    response = await fetch(path, init);
  } catch (e) {
    if (init?.signal?.aborted) throw e;
    throw new Error("메일 프로그램에 연결하지 못했습니다. 실행 중인지 확인해 주세요.");
  }
  const text = await response.text();
  if (!response.ok) {
    let detail = "";
    let login: LoginState | undefined;
    try {
      const problem = JSON.parse(text);
      detail = problem.detail ?? "";
      login = problem.login;
    } catch {
      // 백엔드가 꺼져 있으면 JSON이 아닌 응답이 온다.
    }
    if (response.status === 413) detail = "첨부파일은 모두 합쳐 18MB까지 보낼 수 있습니다.";
    throw new ApiError(detail || "요청을 처리하지 못했습니다. 백엔드가 켜져 있는지 확인해 주세요.", login);
  }
  return (text ? JSON.parse(text) : undefined) as T;
}

export const postJson = (path: string, body: unknown) =>
  api<void>(path, { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(body) });

export const query = (values: Record<string, string | number>) => new URLSearchParams(Object.entries(values).map(([k, v]) => [k, String(v)])).toString();
