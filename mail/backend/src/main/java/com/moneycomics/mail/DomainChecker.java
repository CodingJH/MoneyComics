package com.moneycomics.mail;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.naming.NamingException;

import com.moneycomics.mail.MailProperties.Account;

import org.springframework.stereotype.Service;

/** 보낸 메일이 스팸함에 가지 않으려면 필요한 도메인 설정(DNS)을 확인한다. */
@Service
class DomainChecker {

	enum State {

		OK, WARN, MISSING, ERROR
	}

	record Item(String name, String purpose, State state, String message, List<String> found, List<String> records) {
	}

	/** managed면 네이버처럼 메일 회사가 관리하는 도메인이라 할 일이 없다. */
	record Report(String domain, boolean managed, String smtpHost, List<Item> items) {
	}

	private static final String PURELYMAIL_SPF = "_spf.purelymail.com";

	private static final List<String> PURELYMAIL_SELECTORS = List.of("purelymail1", "purelymail2", "purelymail3");

	private final DnsLookup dns;

	DomainChecker(DnsLookup dns) {
		this.dns = dns;
	}

	Report check(Account account) {
		String domain = account.domain();
		boolean managed = account.provider() != Provider.PURELYMAIL || domain.equals("purelymail.com");
		List<Item> items = managed ? List.of() : List.of(mx(domain), spf(account), dkim(account), dmarc(account));
		return new Report(domain, managed, account.smtp().host(), items);
	}

	private Item mx(String domain) {
		String purpose = "이 도메인으로 오는 메일을 Purelymail이 받게 합니다.";
		List<String> records = List.of("MX  @  50  mailserver.purelymail.com");
		return lookup("MX", purpose, records, domain, "MX", found -> {
			if (found.isEmpty()) {
				return new Result(State.MISSING, "설정이 없어 메일을 받을 수 없습니다.");
			}
			boolean ours = found.stream().allMatch(v -> v.toLowerCase(Locale.ROOT).contains("mailserver.purelymail.com"));
			return ours ? new Result(State.OK, "Purelymail로 받고 있습니다.")
					: new Result(State.WARN, "다른 메일 서버가 섞여 있습니다. Purelymail만 남겨야 합니다.");
		});
	}

	private Item spf(Account account) {
		List<String> includes = new ArrayList<>(List.of(PURELYMAIL_SPF));
		if (account.spfInclude() != null && !account.spfInclude().isBlank()) {
			includes.add(account.spfInclude().strip().toLowerCase(Locale.ROOT));
		}
		boolean relayUnknown = account.usesRelay() && includes.size() == 1;
		String record = "TXT  @  v=spf1 include:" + String.join(" include:", includes) + " ~all";
		return lookup("SPF", "이 도메인으로 메일을 보내도 되는 서버를 알립니다.", List.of(record), account.domain(), "TXT", all -> {
			List<String> found = all.stream().filter(v -> v.toLowerCase(Locale.ROOT).startsWith("v=spf1")).toList();
			if (found.isEmpty()) {
				return new Result(State.MISSING, "설정이 없어 위조 메일로 의심받습니다.", found);
			}
			if (found.size() > 1) {
				return new Result(State.WARN, "SPF가 두 개 이상이면 모두 무효입니다. 하나로 합쳐 주세요.", found);
			}
			List<String> terms = List.of(found.getFirst().toLowerCase(Locale.ROOT).split("\\s+"));
			List<String> missing = includes.stream().filter(i -> !terms.contains("include:" + i)).toList();
			if (!missing.isEmpty()) {
				return new Result(State.WARN, "발송 서버가 빠져 있습니다: " + String.join(", ", missing), found);
			}
			if (relayUnknown) {
				return new Result(State.WARN, "릴레이 회사가 안내한 SPF 값도 들어 있는지 확인해 주세요.", found);
			}
			return new Result(State.OK, "발송 서버가 등록되어 있습니다.", found);
		});
	}

	private Item dkim(Account account) {
		String purpose = "메일에 서명을 넣어 도중에 바뀌지 않았음을 증명합니다.";
		boolean relayOnly = account.usesRelay();
		List<String> selectors = relayOnly ? account.dkimSelectors() : PURELYMAIL_SELECTORS;
		if (selectors.isEmpty()) {
			return new Item("DKIM", purpose, State.WARN,
					"릴레이 회사의 관리 화면에서 도메인 서명(DKIM)이 확인됨 상태인지 봐 주세요.", List.of(), List.of());
		}
		List<String> records = relayOnly ? List.of()
				: List.of("CNAME  purelymail1._domainkey  key1.dkimroot.purelymail.com",
						"CNAME  purelymail2._domainkey  key2.dkimroot.purelymail.com",
						"CNAME  purelymail3._domainkey  key3.dkimroot.purelymail.com");
		try {
			List<String> ready = new ArrayList<>();
			for (String selector : selectors) {
				String name = selector + "._domainkey." + account.domain();
				if (txt(name).stream().anyMatch(v -> v.replace(" ", "").matches("(?s).*p=[A-Za-z0-9+/].*"))) {
					ready.add(selector);
				}
			}
			if (ready.size() == selectors.size()) {
				return new Item("DKIM", purpose, State.OK, "서명 키가 모두 등록되어 있습니다.", ready, records);
			}
			return ready.isEmpty()
					? new Item("DKIM", purpose, State.MISSING, "서명 키가 없어 스팸으로 분류되기 쉽습니다.", ready, records)
					: new Item("DKIM", purpose, State.WARN, "서명 키 일부가 빠져 있습니다.", ready, records);
		}
		catch (NamingException e) {
			return error("DKIM", purpose, records);
		}
	}

	private Item dmarc(Account account) {
		String purpose = "SPF와 DKIM을 통과하지 못한 위조 메일을 어떻게 처리할지 알립니다.";
		// Purelymail 기본 정책은 거부(p=reject)다. 릴레이의 서명이 확인되기 전에 쓰면 보낸 메일이 사라진다.
		List<String> records = List.of(account.usesRelay() ? "TXT  _dmarc  v=DMARC1; p=none" : "CNAME  _dmarc  dmarcroot.purelymail.com");
		try {
			List<String> found = txt("_dmarc." + account.domain()).stream().filter(v -> v.toLowerCase(Locale.ROOT).startsWith("v=dmarc1")).toList();
			if (found.isEmpty()) {
				return new Item("DMARC", purpose, State.MISSING, "설정이 없습니다. Gmail 등은 이 설정을 확인합니다.", found, records);
			}
			if (account.usesRelay() && found.getFirst().replace(" ", "").toLowerCase(Locale.ROOT).contains(";p=reject")) {
				return new Item("DMARC", purpose, State.WARN,
						"거부 정책(p=reject)입니다. 릴레이의 도메인 서명(DKIM)이 확인되지 않았다면 보낸 메일이 거부됩니다.", found, records);
			}
			return found.size() == 1 ? new Item("DMARC", purpose, State.OK, "정책이 등록되어 있습니다.", found, records)
					: new Item("DMARC", purpose, State.WARN, "DMARC가 두 개 이상이면 무효입니다.", found, records);
		}
		catch (NamingException e) {
			return error("DMARC", purpose, records);
		}
	}

	/** CNAME으로 연결된 TXT까지 따라간다. */
	private List<String> txt(String name) throws NamingException {
		List<String> values = dns.find(name, "TXT");
		if (!values.isEmpty()) {
			return values;
		}
		List<String> alias = dns.find(name, "CNAME");
		return alias.isEmpty() ? values : dns.find(alias.getFirst(), "TXT");
	}

	private record Result(State state, String message, List<String> found) {

		Result(State state, String message) {
			this(state, message, null);
		}
	}

	private interface Judge {

		Result judge(List<String> found);
	}

	private Item lookup(String name, String purpose, List<String> records, String host, String type, Judge judge) {
		try {
			List<String> found = dns.find(host, type);
			Result result = judge.judge(found);
			return new Item(name, purpose, result.state(), result.message(),
					result.found() == null ? found : result.found(), records);
		}
		catch (NamingException e) {
			return error(name, purpose, records);
		}
	}

	private static Item error(String name, String purpose, List<String> records) {
		return new Item(name, purpose, State.ERROR, "DNS를 조회하지 못했습니다. 잠시 뒤 다시 확인해 주세요.", List.of(), records);
	}
}
