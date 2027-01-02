package com.moneycomics.mail;

import java.io.IOException;
import java.time.Duration;
import java.time.InstantSource;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import com.moneycomics.mail.MailProperties.Account;
import com.moneycomics.mail.MailProperties.Server;
import com.moneycomics.mail.MailWatcher.Listener;
import com.moneycomics.mail.MailWatcher.Timing;

import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** 가짜 메일 서버에 실제로 IDLE로 연결해, 새 메일 소식이 오는지 확인한다. 기다리는 시간은 짧게 줄였다. */
class MailWatcherTests {

	private static final String MAIL = "From: a@example.com\nSubject: hi\n\nhi\n";

	private final BlockingQueue<String> events = new LinkedBlockingQueue<>();

	private final Listener listener = event -> {
		if (!event.equals(MailWatcher.PING)) {
			events.add(event);
		}
	};

	private FakeMailServer server;

	private Account account;

	private MailWatcher watcher;

	@BeforeEach
	void start() throws Exception {
		server = new FakeMailServer(0, 0);
		account = new Account("contact@moneycomics.com", "", FakeMailServer.PASSWORD,
				new Server("127.0.0.1", server.imapPort(), null, null), null, null, List.of());
		watcher = new MailWatcher(new ImapConnections(InstantSource.system()),
				new Timing(Duration.ofMillis(50), Duration.ofMillis(400), Duration.ofMillis(50), Duration.ofMillis(100)));
	}

	@AfterEach
	void stop() throws Exception {
		watcher.close();
		server.close();
	}

	@Test
	void tellsEveryScreenAboutNewMailWithOneConnection() throws Exception {
		BlockingQueue<String> other = new LinkedBlockingQueue<>();
		watcher.listen(account, listener);
		watcher.listen(account, event -> {
			if (!event.equals(MailWatcher.PING)) {
				other.add(event);
			}
		});
		until(() -> server.idling() == 1);
		server.receive(MAIL);
		assertThat(events.poll(3, TimeUnit.SECONDS)).isEqualTo(MailWatcher.NEW_MAIL);
		assertThat(other.poll(3, TimeUnit.SECONDS)).isEqualTo(MailWatcher.NEW_MAIL);
		assertThat(server.logins).isEqualTo(1);
	}

	@Test
	void keepsTheConnectionAliveAndStillHearsNewMail() throws Exception {
		watcher.listen(account, listener);
		until(() -> server.idling() == 1);
		Thread.sleep(1_500);
		until(() -> server.idling() == 1);
		server.receive(MAIL);
		assertThat(events.poll(3, TimeUnit.SECONDS)).isEqualTo(MailWatcher.NEW_MAIL);
		assertThat(server.logins).isEqualTo(1);
	}

	@Test
	void reconnectsAndRefreshesAfterTheConnectionDrops() throws Exception {
		watcher.listen(account, listener);
		until(() -> server.idling() == 1);
		server.dropConnections();
		assertThat(events.poll(3, TimeUnit.SECONDS)).isEqualTo(MailWatcher.NEW_MAIL);
		until(() -> server.idling() == 1);
		server.receive(MAIL);
		assertThat(events.poll(3, TimeUnit.SECONDS)).isEqualTo(MailWatcher.NEW_MAIL);
	}

	@Test
	void noticesASilentlyDeadConnection() throws Exception {
		watcher.listen(account, listener);
		until(() -> server.idling() == 1);
		server.silent = true;
		until(() -> server.logins > 1);
	}

	@Test
	void disconnectsWhenNoScreenIsOpen() throws Exception {
		watcher.listen(account, listener);
		until(() -> server.idling() == 1);
		watcher.unlisten(account, listener);
		until(() -> server.idling() == 0);

		watcher.listen(account, event -> {
			throw new IOException("closed");
		});
		until(() -> server.logins == 2);
		until(() -> server.idling() == 0);
		Thread.sleep(300);
		assertThat(server.logins).isEqualTo(2);
	}

	@Test
	void wrongPasswordIsNotSentAgainAndAgain() throws Exception {
		server.password = "changed";
		watcher.listen(account, listener);
		until(() -> server.logins == 1);
		Thread.sleep(600);
		assertThat(server.logins).isEqualTo(1);
	}

	@Test
	void tellsTheScreenHowSavingTheSentMailWent() throws Exception {
		MimeMessage sent = FakeMailServer.parse("Message-ID: <s@x>\r\nSubject: s\r\n\r\nhi\r\n".getBytes());
		AfterSend afterSend = new AfterSend(new Mailbox(new ImapConnections(InstantSource.system())), watcher);
		watcher.listen(account, listener);
		afterSend.finish(account, sent, null, null);
		assertThat(events.poll(3, TimeUnit.SECONDS)).isEqualTo(AfterSend.DONE);
		assertThat(server.boxes.get("Sent").mails).hasSize(1);

		// 화면이 잠깐 끊긴 사이의 실패도 다시 연결되면 알린다.
		watcher.unlisten(account, listener);
		server.boxes.get("Sent").mails.clear();
		server.full = true;
		afterSend.finish(account, sent, null, null);
		afterSend.close();
		assertThat(events).isEmpty();
		watcher.listen(account, listener);
		assertThat(events.poll(3, TimeUnit.SECONDS)).isEqualTo(AfterSend.NOT_SAVED);
	}

	@Test
	void givesUpQuietlyWithoutServerSupport() throws Exception {
		server.capabilities = "IMAP4rev1";
		watcher.listen(account, listener);
		until(() -> server.logins == 1);
		Thread.sleep(400);
		assertThat(server.logins).isEqualTo(1);
		assertThat(events).isEmpty();
	}

	private static void until(BooleanSupplier condition) throws InterruptedException {
		long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
		while (!condition.getAsBoolean()) {
			assertThat(System.nanoTime()).as("기다리던 상태가 되지 않음").isLessThan(end);
			Thread.sleep(10);
		}
	}
}
