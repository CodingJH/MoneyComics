import type { Video } from "./api";
import { thumbUrl } from "./site";

/**
 * 쇼츠에는 큰 썸네일(hq720)이 없는 것이 있다. 없으면 같은 그림의 한 단계 작은 크기를 쓴다.
 * 확인한 결과는 하루 동안 재사용하고, 확인하지 못하면 큰 썸네일을 그대로 쓴다.
 */
export async function findThumb({ youtubeId, type }: Pick<Video, "youtubeId" | "type">) {
  const large = thumbUrl(youtubeId);
  if (type !== "SHORTS") return large;
  const status = await fetch(large, { method: "HEAD", next: { revalidate: 86400 }, signal: AbortSignal.timeout(2000) })
    .then((res) => res.status, () => 0);
  return status === 404 ? thumbUrl(youtubeId, "sddefault") : large;
}
