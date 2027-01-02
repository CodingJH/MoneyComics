"use client";

import { useEffect, useState } from "react";
import { ApiError, type Detail, type LoginState, type MessagePage, type Summary, api, postJson, query } from "./api";

type State<T> = { path: string | null; tick?: number; data?: T; error?: string; login?: LoginState };

/** 한 번 받은 목록과 메일. 다시 열면 기다리지 않고 이것부터 보여 준다. 브라우저 탭의 메모리에만 있다. */
const cache = new Map<string, unknown>();
const MAX_CACHED = 200;
const PRELOAD_DETAILS = 10;
/** 커서 미리 받지 않는 메일. 다시 물어보지 않게 적어 둔다. */
const skipped = new Set<string>();

function remember(path: string, data: unknown) {
  cache.delete(path);
  cache.set(path, data);
  if (cache.size > MAX_CACHED) cache.delete(cache.keys().next().value!);
}

export const listPath = (base: string, folder: string, q = "", page = 1) => `${base}/messages?${query({ folder, q, page })}`;

/** 아직 보지 않은 편지함의 첫 페이지를 미리 받아 둔다. */
export async function preload(path: string) {
  if (!cache.has(path)) remember(path, await api(path));
}

export const detailPath = (base: string, folder: string, uid: number) => `${base}/messages/${uid}?${query({ folder })}`;

/** 목록 위쪽 메일의 본문을 한꺼번에 미리 받아 둔다. 이미 받은 메일은 읽음 같은 표시만 목록에 맞춘다. */
export async function preloadDetails(base: string, folder: string, items: Summary[]) {
  for (const item of items) {
    const path = detailPath(base, folder, item.uid);
    const detail = cache.get(path) as Detail | undefined;
    if (detail) cache.set(path, { ...detail, summary: item });
  }
  const paths = new Map(items.slice(0, PRELOAD_DETAILS).map((m) => [m.uid, detailPath(base, folder, m.uid)]));
  const wanted = [...paths].filter(([, path]) => !cache.has(path) && !skipped.has(path));
  if (!wanted.length) return;
  const details = await api<Detail[]>(`${base}/messages/small?${query({ folder, uids: wanted.map(([uid]) => uid).join(",") })}`);
  for (const detail of details) {
    const path = paths.get(detail.summary.uid);
    if (path && !cache.has(path)) remember(path, detail);
  }
  for (const [, path] of wanted) if (!cache.has(path)) skipped.add(path);
}

/** 옮겼거나 옮기는 중인 메일. 서버 처리가 끝나기 전에 받은 목록에 섞여 있어도 보여 주지 않는다. 번호(uid)는 다시 쓰이지 않는다. */
const gone = new Set<string>();

export const isGone = (base: string, folder: string, uid: number) => gone.has(detailPath(base, folder, uid));

/** 목록에서 먼저 빼고 서버에 옮겨 달라고 한다. 실패하면 되돌리고 오류를 던진다. */
export async function moveAway(base: string, folder: string, uids: number[], to: string) {
  const paths = uids.map((uid) => detailPath(base, folder, uid));
  paths.forEach((path) => gone.add(path));
  try {
    await postJson(`${base}/messages/move?to=${to}`, { folder, uids });
  } catch (e) {
    paths.forEach((path) => gone.delete(path));
    throw e;
  }
  paths.forEach((path) => cache.delete(path));
}

/** 되돌릴 수 없는 작업이라, 서버가 지웠다고 답한 뒤에야 목록에서 뺀다. */
export async function deleteForever(base: string, folder: string, uids: number[]) {
  await postJson(`${base}/messages/delete`, { folder, uids });
  for (const path of uids.map((uid) => detailPath(base, folder, uid))) {
    gone.add(path);
    cache.delete(path);
  }
}

/** 읽음 같은 표시가 바뀐 것을 기억해 둔 목록과 메일에도 반영한다. */
export function patchCached(base: string, folder: string, uid: number, change: Partial<Summary>) {
  const path = detailPath(base, folder, uid);
  const detail = cache.get(path) as Detail | undefined;
  if (detail) cache.set(path, { ...detail, summary: { ...detail.summary, ...change } });
  for (const [path, value] of cache) {
    if (!path.startsWith(`${base}/messages?${query({ folder })}&`)) continue;
    const list = value as MessagePage;
    if (!list.items.some((m) => m.uid === uid)) continue;
    cache.set(path, { ...list, items: list.items.map((m) => (m.uid === uid ? { ...m, ...change } : m)) });
  }
}

/**
 * path를 읽는다. tick이 바뀌면 보던 내용을 둔 채 다시 읽는다. path가 null이면 읽지 않는다.
 * keep이 "stale"이면 기억해 둔 내용을 먼저 보여 주고 새로 받는다. "forever"면 내용이 바뀌지 않는 것이라 다시 받지 않는다.
 */
export function useLoad<T>(path: string | null, tick = 0, keep?: "stale" | "forever") {
  const [state, setState] = useState<State<T>>({ path: null });
  const cached = keep && path ? (cache.get(path) as T | undefined) : undefined;

  useEffect(() => {
    if (!path) return;
    if (keep === "forever" && cache.has(path)) {
      setState({ path, tick, data: cache.get(path) as T });
      return;
    }
    const controller = new AbortController();
    api<T>(path, { signal: controller.signal }).then(
      (data) => {
        if (controller.signal.aborted) return;
        if (keep) remember(path, data);
        setState({ path, tick, data });
      },
      (e: Error) => {
        if (controller.signal.aborted) return;
        setState((old) => ({
          path,
          tick,
          data: old.path === path && old.data ? old.data : keep ? (cache.get(path) as T | undefined) : undefined,
          error: e.message,
          login: e instanceof ApiError ? e.login : undefined,
        }));
      },
    );
    return () => controller.abort();
  }, [path, tick, keep]);

  const current = state.path === path;
  const data = current ? state.data : cached;
  return {
    data,
    error: current ? state.error : undefined,
    login: current ? state.login : undefined,
    /** 마지막으로 끝난(성공이든 실패든) 읽기의 tick */
    settled: current ? state.tick : undefined,
    loading: path !== null && !current && data === undefined,
  };
}
