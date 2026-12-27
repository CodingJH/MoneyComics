package com.moneycomics.mail;

import java.util.List;
import java.util.Map;

import com.moneycomics.mail.DomainChecker.Report;
import com.moneycomics.mail.DomainChecker.State;
import com.moneycomics.mail.MailProperties.Account;
import com.moneycomics.mail.MailProperties.Server;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DomainCheckerTests {

	private static final Map<String, List<String>> GOOD = Map.of("MX moneycomics.com", List.of("50 mailserver.purelymail.com."),
			"TXT moneycomics.com", List.of("other=1", "v=spf1 include:_spf.purelymail.com ~all"),
			"CNAME purelymail1._domainkey.moneycomics.com", List.of("key1.dkimroot.purelymail.com."),
			"CNAME purelymail2._domainkey.moneycomics.com", List.of("key2.dkimroot.purelymail.com."),
			"CNAME purelymail3._domainkey.moneycomics.com", List.of("key3.dkimroot.purelymail.com."),
			"TXT key1.dkimroot.purelymail.com.", List.of("v=DKIM1; k=rsa; p=MIIB"),
			"TXT key2.dkimroot.purelymail.com.", List.of("v=DKIM1; k=rsa; p=MIIB"),
			"TXT key3.dkimroot.purelymail.com.", List.of("v=DKIM1; k=rsa; p=MIIB"),
			"TXT _dmarc.moneycomics.com", List.of("v=DMARC1; p=quarantine"));

	@Test
	void allGoodWithPurelymail() {
		assertThat(states(GOOD, account(null, null))).containsExactly(State.OK, State.OK, State.OK, State.OK);
	}

	@Test
	void nothingRegistered() {
		assertThat(states(Map.of(), account(null, null))).containsOnly(State.MISSING);
	}

	@Test
	void relayNeedsItsOwnSpfAndDkim() {
		Server relay = new Server("smtp.relay.example", 587, "u", "p");
		assertThat(states(GOOD, account(relay, "spf.relay.example"))).containsExactly(State.OK, State.WARN, State.WARN, State.OK);
	}

	@Test
	void rejectPolicyIsRiskyOnlyWithARelay() {
		Map<String, List<String>> reject = Map.of("TXT _dmarc.moneycomics.com", List.of("v=DMARC1; p=reject"));
		assertThat(states(reject, account(null, null)).get(3)).isEqualTo(State.OK);
		assertThat(states(reject, account(new Server("smtp.relay.example", 587, "u", "p"), null)).get(3)).isEqualTo(State.WARN);
	}

	@Test
	void twoSpfRecordsAreInvalid() {
		String spf = "v=spf1 include:_spf.purelymail.com ~all";
		assertThat(states(Map.of("TXT moneycomics.com", List.of(spf, spf)), account(null, null)).get(1)).isEqualTo(State.WARN);
	}

	@Test
	void providerDomainsNeedNothing() {
		Report report = checker(Map.of()).check(new Account("someone@naver.com", "", "p", null, null, null, List.of()));
		assertThat(report.managed()).isTrue();
		assertThat(report.smtpHost()).isEqualTo("smtp.naver.com");
	}

	private static List<State> states(Map<String, List<String>> records, Account account) {
		return checker(records).check(account).items().stream().map(DomainChecker.Item::state).toList();
	}

	private static Account account(Server smtp, String spfInclude) {
		return new Account("Contact@MoneyComics.com", "머니코믹스", "p", null, smtp, spfInclude, List.of());
	}

	private static DomainChecker checker(Map<String, List<String>> records) {
		return new DomainChecker(new DnsLookup() {
			@Override
			List<String> find(String name, String type) {
				return records.getOrDefault(type + " " + name, List.of());
			}
		});
	}
}
