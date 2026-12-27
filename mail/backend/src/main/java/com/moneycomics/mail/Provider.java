package com.moneycomics.mail;

import java.util.Arrays;
import java.util.List;

/** 주소의 도메인으로 메일 서버를 정한다. 목록에 없는 도메인(moneycomics.com 등)은 Purelymail로 본다. */
enum Provider {

	NAVER("imap.naver.com", "smtp.naver.com", "naver.com"),
	GMAIL("imap.gmail.com", "smtp.gmail.com", "gmail.com"),
	DAUM("imap.daum.net", "smtp.daum.net", "daum.net", "hanmail.net"),
	PURELYMAIL("imap.purelymail.com", "smtp.purelymail.com");

	final String imapHost;

	final String smtpHost;

	private final List<String> domains;

	Provider(String imapHost, String smtpHost, String... domains) {
		this.imapHost = imapHost;
		this.smtpHost = smtpHost;
		this.domains = List.of(domains);
	}

	static Provider of(String domain) {
		return Arrays.stream(values()).filter(p -> p.domains.contains(domain)).findFirst().orElse(PURELYMAIL);
	}
}
