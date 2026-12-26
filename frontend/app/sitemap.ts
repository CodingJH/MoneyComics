import type { MetadataRoute } from "next";
import { getVideos } from "@/lib/api";
import { SITE_URL, videoPath } from "@/lib/site";

export const dynamic = "force-dynamic";

const SIZE = 48;

export default async function sitemap(): Promise<MetadataRoute.Sitemap> {
  const urls: MetadataRoute.Sitemap = [{ url: SITE_URL }, { url: `${SITE_URL}/videos` }];
  for (let page = 1; ; page++) {
    const { items, total } = await getVideos({ page, size: SIZE });
    for (const v of items) urls.push({ url: SITE_URL + videoPath(v.youtubeId), lastModified: v.publishedAt });
    if (page * SIZE >= total || !items.length) return urls;
  }
}
