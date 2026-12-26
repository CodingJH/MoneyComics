import type { Metadata, Viewport } from "next";
import type { ReactNode } from "react";
import Footer from "@/components/Footer";
import Header from "@/components/Header";
import "./globals.css";

export const metadata: Metadata = {
  title: { default: "머니코믹스", template: "%s | 머니코믹스" },
  description: "실컷 웃다보면 이해되는 경제, 유튜브 채널 머니코믹스를 소개합니다.",
  icons: { icon: "/brand/moneycomics.jpg" },
};

export const viewport: Viewport = { themeColor: "#ffffff" };

export default function RootLayout({ children }: { children: ReactNode }) {
  return (
    <html lang="ko" data-scroll-behavior="smooth">
      <body>
        <a className="skip" href="#main">본문 바로가기</a>
        <Header />
        <main id="main">{children}</main>
        <Footer />
      </body>
    </html>
  );
}
