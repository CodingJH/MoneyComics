package com.moneycomics.mail;

import java.nio.charset.Charset;
import java.util.Base64;

/** 테스트와 화면 확인에 쓰는 가상의 메일. */
final class SampleMails {

	private static final String PIXEL = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==";

	private SampleMails() {
	}

	static void fill(FakeMailServer server) {
		for (int i = 1; i <= 35; i++) {
			server.receive("""
					From: news%d@example.com
					To: contact@moneycomics.com
					Subject: Weekly update %d
					Date: Tue, 1 Dec 2026 10:%02d:00 +0900
					Message-ID: <news%d@example.com>
					Content-Type: text/plain; charset=UTF-8

					Update number %d.
					""".formatted(i, i, i, i, i)).flags.add("\\Seen");
		}
		server.receive(legacyKorean());
		server.receive(html());
		server.receive(withAttachment());
	}

	/** 오래된 국내 메일: 이름은 ks_c_5601-1987이지만 EUC-KR에 없는 글자(뷁)가 들어 있다. */
	static String legacyKorean() {
		String body = Base64.getMimeEncoder().encodeToString("안녕하세요. 뷁 글자도 보입니다.".getBytes(Charset.forName("x-windows-949")));
		return """
				From: =?UTF-8?B?6rmA7LKg7IiY?= <kim@example.co.kr>
				To: contact@moneycomics.com
				Subject: =?UTF-8?B?7Lac7Jew66OMIOusuOydmA==?=
				Date: Fri, 25 Dec 2026 14:00:00 +0900
				Message-ID: <legacy@example.co.kr>
				Content-Type: text/plain; charset="ks_c_5601-1987"
				Content-Transfer-Encoding: base64

				""" + body + "\n";
	}

	static String html() {
		return """
				From: "Brand Team" <brand@example.com>
				To: contact@moneycomics.com
				Cc: cc@example.com
				Subject: =?UTF-8?B?6rSR6rOgIO2YkeyXhSDsoJzslYg=?=
				Date: Sat, 26 Dec 2026 11:30:00 +0900
				Message-ID: <html@example.com>
				References: <first@example.com>
				Content-Type: multipart/related; boundary=R

				--R
				Content-Type: multipart/alternative; boundary=A

				--A
				Content-Type: text/plain; charset=UTF-8

				광고 협업을 제안드립니다.
				--A
				Content-Type: text/html; charset=UTF-8

				<html><head><style>h1{color:#0a5}</style></head><body><h1>광고 협업 제안</h1><p>안녕하세요. 광고 협업을 제안드립니다.</p>
				<p><a href="https://example.com/">소개 자료</a></p><img src="cid:logo@x" width="40" height="40" alt="logo"><img src="https://tracker.invalid/pixel.gif" alt="">
				<script>document.body.innerHTML='SCRIPT RAN'; parent.document.title='HACKED'</script><img src=x onerror="parent.document.title='HACKED'"></body></html>
				--A--
				--R
				Content-Type: image/png; name=logo.png
				Content-ID: <logo@x>
				Content-Disposition: inline; filename=logo.png
				Content-Transfer-Encoding: base64

				%s
				--R--
				""".formatted(PIXEL);
	}

	static String withAttachment() {
		return """
				From: =?UTF-8?B?7J207JiB7Z2s?= <lee@example.com>
				To: contact@moneycomics.com
				Subject: =?UTF-8?B?6rOE7JW97IScIOuztOuCtOuTnOumveuLiOuLpA==?=
				Date: Sun, 27 Dec 2026 09:15:00 +0900
				Message-ID: <attach@example.com>
				Content-Type: multipart/mixed; boundary=M

				--M
				Content-Type: text/plain; charset=UTF-8

				계약서 초안을 첨부합니다.
				확인 부탁드립니다.
				--M
				Content-Type: application/pdf; name="=?UTF-8?B?6rOE7JW97IScLnBkZg==?="
				Content-Disposition: attachment; filename="=?UTF-8?B?6rOE7JW97IScLnBkZg==?="
				Content-Transfer-Encoding: base64

				JVBERi10ZXN0
				--M--
				""";
	}
}
