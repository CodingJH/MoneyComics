import type { NextConfig } from "next";

const API_BASE_URL = process.env.MAIL_API_BASE_URL ?? "http://127.0.0.1:8090";

// 메일 본문이 다른 주소로 옮겨 가거나 이 화면이 다른 사이트에 끼워지는 것을 막는다.
const CSP = "frame-src 'self'; frame-ancestors 'none'; object-src 'none'; base-uri 'self'; form-action 'self'";

const config: NextConfig = {
  rewrites: async () => [{ source: "/api/:path*", destination: `${API_BASE_URL}/api/:path*` }],
  headers: async () => [
    {
      source: "/:path*",
      headers: [
        { key: "Content-Security-Policy", value: CSP },
        { key: "Referrer-Policy", value: "same-origin" },
        { key: "X-Content-Type-Options", value: "nosniff" },
        { key: "X-DNS-Prefetch-Control", value: "off" },
      ],
    },
  ],
  allowedDevOrigins: ["127.0.0.1", "localhost"],
  // 첨부파일이 큰 메일은 보내는 데 30초(기본값)를 넘길 수 있다.
  experimental: { proxyTimeout: 180_000 },
};

export default config;
