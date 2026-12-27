package com.moneycomics.mail;

import java.util.List;
import java.util.Locale;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("mail")
record MailProperties(@DefaultValue List<Account> accounts, @DefaultValue List<String> allowedHosts,
		@DefaultValue("50") int maxRecipients) {

	/**
	 * imap과 smtp는 비워 두면 주소에 맞는 기본 서버를 쓴다. smtp를 채우면 그 서버가 발송 릴레이가 된다.
	 * spfInclude와 dkimSelectors는 릴레이 회사가 안내한 값으로, 도메인 점검에 쓴다.
	 */
	record Account(String address, String name, String password, Server imap, Server smtp, String spfInclude,
			@DefaultValue List<String> dkimSelectors) {

		Account {
			if (address == null || !address.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
				throw new IllegalArgumentException("메일 주소 형식이 올바르지 않습니다.");
			}
			address = address.toLowerCase(Locale.ROOT);
			name = name == null ? "" : name.strip();
			Provider provider = Provider.of(address.substring(address.indexOf('@') + 1));
			imap = Server.orDefault(imap, provider.imapHost, 993, address, password);
			smtp = Server.orDefault(smtp, provider.smtpHost, 465, address, password);
		}

		String domain() {
			return address.substring(address.indexOf('@') + 1);
		}

		Provider provider() {
			return Provider.of(domain());
		}

		boolean usesRelay() {
			return !smtp.host().equals(provider().smtpHost);
		}

		@Override
		public String toString() {
			return address;
		}
	}

	record Server(String host, Integer port, String username, String password) {

		private static Server orDefault(Server s, String host, int port, String username, String password) {
			if (s == null || blank(s.host)) {
				return new Server(host, port, username, password);
			}
			return new Server(s.host, s.port == null ? Integer.valueOf(port) : s.port,
					blank(s.username) ? username : s.username, blank(s.password) ? password : s.password);
		}

		/** 자동 테스트용 서버만 암호화 없이 연결한다. */
		boolean loopback() {
			return host.equals("127.0.0.1");
		}

		@Override
		public String toString() {
			return host + ":" + port;
		}
	}

	private static boolean blank(String s) {
		return s == null || s.isBlank();
	}
}
