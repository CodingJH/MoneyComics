"use client";

import { useEffect, useState } from "react";
import { ApiError, type LoginState, api } from "./api";

type State<T> = { path: string | null; data?: T; error?: string; login?: LoginState };

/** path를 읽는다. tick이 바뀌면 보던 내용을 둔 채 다시 읽는다. path가 null이면 읽지 않는다. */
export function useLoad<T>(path: string | null, tick = 0) {
  const [state, setState] = useState<State<T>>({ path: null });

  useEffect(() => {
    if (!path) return;
    const controller = new AbortController();
    api<T>(path, { signal: controller.signal }).then(
      (data) => setState({ path, data }),
      (e: Error) => {
        if (!controller.signal.aborted) setState((old) => ({ path, data: old.path === path ? old.data : undefined, error: e.message, login: e instanceof ApiError ? e.login : undefined }));
      },
    );
    return () => controller.abort();
  }, [path, tick]);

  const current = state.path === path;
  return { data: current ? state.data : undefined, error: current ? state.error : undefined, login: current ? state.login : undefined, loading: path !== null && !current };
}
