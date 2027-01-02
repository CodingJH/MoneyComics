package com.moneycomics.mail;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import com.moneycomics.mail.LoginGuard.LoginFailedException;
import com.moneycomics.mail.LoginGuard.State;
import com.moneycomics.mail.MailProperties.Account;
import com.moneycomics.mail.MailProperties.Server;

import jakarta.mail.MessagingException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/** 시계를 직접 움직이며, 가짜 메일 서버에 실제로 몇 번 로그인하는지 센다. */
class LoginGuardTests {

	private FakeMailServer server;

	private Account account;

	private Instant now = Instant.parse("2027-01-02T00:00:00Z");

	private final ImapConnections connections = new ImapConnections(() -> now);

	@BeforeEach
	void start() throws Exception {
		server = new FakeMailServer(0, 0);
		server.password = "changed";
		account = account(null);
	}

	@AfterEach
	void stop() throws Exception {
		connections.close();
		server.close();
	}

	@Test
	void stopsAfterThreeAutomaticFailures() {
		assertThat(read()).isEqualTo(new State(1, 3, false, 0));
		assertThat(read()).isEqualTo(new State(1, 3, false, 0));
		assertThat(server.logins).isEqualTo(1);
		pass(60);
		assertThat(read()).isEqualTo(new State(2, 3, false, 0));
		pass(60);
		assertThat(read()).isEqualTo(new State(3, 3, true, 0));
		for (int i = 0; i < 10; i++) {
			pass(60);
			assertThat(read().locked()).isTrue();
		}
		assertThat(server.logins).isEqualTo(3);
	}

	@Test
	void retriesOncePerMinuteAndOnlyWhenAsked() {
		lock();
		assertThat(retry()).isEqualTo(new State(3, 3, true, 60));
		assertThat(server.logins).isEqualTo(4);
		pass(59);
		assertThat(retry()).isEqualTo(new State(3, 3, true, 1));
		assertThat(read()).isEqualTo(new State(3, 3, true, 1));
		assertThat(server.logins).isEqualTo(4);
		pass(1);
		assertThat(read()).isEqualTo(new State(3, 3, true, 0));
		assertThat(server.logins).isEqualTo(4);
		retry();
		assertThat(server.logins).isEqualTo(5);
	}

	@Test
	void startsOverAfterSuccess() throws Exception {
		lock();
		server.password = FakeMailServer.PASSWORD;
		connections.retry(account);
		assertThat(connections.<Boolean>read(account, store -> store.isConnected())).isTrue();
		connections.requireSendable(account);
		assertThat(server.logins).isEqualTo(4);

		server.password = "changed";
		server.dropConnections();
		assertThat(read()).isEqualTo(new State(1, 3, false, 0));
	}

	@Test
	void networkErrorsAreNotCountedAsLoginFailures() throws Exception {
		server.close();
		for (int i = 0; i < 5; i++) {
			MessagingException e = catchThrowableOfType(MessagingException.class, () -> connections.read(account, store -> null));
			assertThat(e).isNotNull().isNotInstanceOf(LoginFailedException.class);
		}
	}

	@Test
	void blocksSendingOnlyWithTheSamePassword() throws Exception {
		connections.requireSendable(account);
		read();
		assertThat(catchThrowableOfType(LoginFailedException.class, () -> connections.requireSendable(account))).isNotNull();
		connections.requireSendable(account(new Server("relay.example.com", 465, "relay", "other")));
	}

	private Account account(Server smtp) {
		return new Account("contact@moneycomics.com", "", FakeMailServer.PASSWORD,
				new Server("127.0.0.1", server.imapPort(), null, null), smtp, null, List.of());
	}

	private void lock() {
		for (int i = 0; i < 3; i++) {
			read();
			pass(60);
		}
		assertThat(server.logins).isEqualTo(3);
	}

	private void pass(int seconds) {
		now = now.plus(Duration.ofSeconds(seconds));
	}

	private State read() {
		return catchThrowableOfType(LoginFailedException.class, () -> connections.read(account, store -> store.getDefaultFolder().list("*"))).state;
	}

	private State retry() {
		return catchThrowableOfType(LoginFailedException.class, () -> connections.retry(account)).state;
	}
}
