import type { Metadata, Viewport } from "next";
import type { ReactNode } from "react";
import Footer from "@/components/Footer";
import Header from "@/components/Header";
import { SITE_URL } from "@/lib/site";
import "./globals.css";

const description = "실컷 웃다보면 이해되는 경제. 유튜브 채널 머니코믹스의 영상, 쇼츠, 라이브를 한곳에서 보세요.";

export const metadata: Metadata = {
  metadataBase: new URL(SITE_URL),
  title: { default: "머니코믹스", template: "%s | 머니코믹스" },
  description,
  icons: { icon: "/brand/moneycomics.jpg" },
  openGraph: { siteName: "머니코믹스", locale: "ko_KR", type: "website", description, images: "/brand/moneycomics.jpg" },
};

export const viewport: Viewport = { themeColor: "#ffffff" };

export default function RootLayout({ children }: { children: ReactNode }) {
  return (
    <html lang="ko" data-scroll-behavior="smooth">
      <body>
        <a className="skip" href="#main">본문 바로가기</a>
        <div className="progress" aria-hidden="true" />
        <Header />
        <main id="main">{children}</main>
        <Footer />
      </body>
    </html>
  );
}
