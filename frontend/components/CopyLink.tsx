"use client";

import { useEffect, useState } from "react";
import { shareUrl } from "@/lib/site";
import { CheckIcon, LinkIcon } from "./icons";

async function copy(text: string) {
  if (navigator.clipboard) return navigator.clipboard.writeText(text);
  // http 주소(같은 와이파이의 휴대폰 등)에서는 clipboard API가 없다.
  const area = Object.assign(document.createElement("textarea"), { value: text });
  area.style.cssText = "position:fixed;opacity:0";
  document.body.append(area);
  area.select();
  const ok = document.execCommand("copy");
  area.remove();
  if (!ok) throw new Error("copy failed");
}

type Props = { id: string; className?: string; iconOnly?: boolean };

export default function CopyLink({ id, className, iconOnly = false }: Props) {
  const [state, setState] = useState<"" | "done" | "failed">("");
  useEffect(() => {
    if (!state) return;
    const timer = setTimeout(() => setState(""), 2000);
    return () => clearTimeout(timer);
  }, [state]);

  const label = state === "done" ? "복사했습니다" : state === "failed" ? "복사하지 못했습니다" : "링크 복사";
  return (
    <button
      type="button"
      className={className}
      data-tip={iconOnly ? label : undefined}
      aria-label={iconOnly ? label : undefined}
      onClick={() => copy(shareUrl(id)).then(() => setState("done"), () => setState("failed"))}
    >
      {state === "done" ? <CheckIcon /> : <LinkIcon />}
      {!iconOnly && <span aria-live="polite">{label}</span>}
    </button>
  );
}
