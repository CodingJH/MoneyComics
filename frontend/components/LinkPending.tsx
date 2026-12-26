"use client";

import { useLinkStatus } from "next/link";
import { useEffect } from "react";

/** 링크 안에 넣어 두면, 다음 화면을 불러오는 동안 화면 맨 위에 빨간 진행 막대가 나온다. */
export default function LinkPending() {
  const { pending } = useLinkStatus();
  useEffect(() => {
    if (!pending) return;
    document.documentElement.dataset.loading = "";
    return () => { delete document.documentElement.dataset.loading; };
  }, [pending]);
  return null;
}
