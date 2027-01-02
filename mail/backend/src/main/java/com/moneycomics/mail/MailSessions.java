package com.moneycomics.mail;

import java.time.Duration;
import java.util.Properties;

import com.moneycomics.mail.MailProperties.Account;
import com.moneycomics.mail.MailProperties.Server;

import jakarta.mail.Session;

final class MailSessions {

	static final Duration TIMEOUT = Duration.ofMinutes(1);

	private MailSessions() {
	}

	static Session imap(Account account, Duration timeout) {
		Properties p = common("imap", account.imap(), 993);
		p.setProperty("mail.imap.timeout", String.valueOf(timeout.toMillis()));
		// 읽어도 서버가 멋대로 읽음 표시를 하지 않게 하고, 큰 첨부는 1MB씩 받는다.
		p.setProperty("mail.imap.peek", "true");
		p.setProperty("mail.imap.fetchsize", "1048576");
		return Session.getInstance(p);
	}

	static Session smtp(Account account) {
		Properties p = common("smtp", account.smtp(), 465);
		p.setProperty("mail.smtp.auth", "true");
		// 서버가 메일을 받았다고 답한 뒤의 끝인사는 기다리지 않는다.
		p.setProperty("mail.smtp.quitwait", "false");
		// 메일 헤더에 이 PC의 이름이 남지 않게 한다.
		p.setProperty("mail.smtp.localhost", account.domain());
		return Session.getInstance(p);
	}

	/** 전용 포트면 처음부터 TLS, 아니면 STARTTLS를 강제한다. 암호화되지 않으면 연결하지 않는다. */
	private static Properties common(String protocol, Server server, int tlsPort) {
		Properties p = new Properties();
		String prefix = "mail." + protocol + ".";
		p.setProperty(prefix + "connectiontimeout", "15000");
		p.setProperty(prefix + "timeout", String.valueOf(TIMEOUT.toMillis()));
		p.setProperty(prefix + "writetimeout", String.valueOf(TIMEOUT.toMillis()));
		if (!server.loopback()) {
			p.setProperty(prefix + (server.port() == tlsPort ? "ssl.enable" : "starttls.enable"), "true");
			p.setProperty(prefix + "starttls.required", String.valueOf(server.port() != tlsPort));
			p.setProperty(prefix + "ssl.checkserveridentity", "true");
		}
		return p;
	}
}
