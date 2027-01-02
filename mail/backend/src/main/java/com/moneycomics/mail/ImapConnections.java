package com.moneycomics.mail;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import com.moneycomics.mail.MailProperties.Account;
import com.moneycomics.mail.MailProperties.Server;

import jakarta.annotation.PreDestroy;
import jakarta.mail.AuthenticationFailedException;
import jakarta.mail.MessagingException;
import org.eclipse.angus.mail.imap.IMAPStore;

import org.springframework.stereotype.Component;

/** 계정마다 IMAP 연결 하나를 열어 두고 차례로 쓴다. 요청마다 새로 로그인하면 느리고 서버의 접속 제한에 걸린다. */
@Component
class ImapConnections {

	@FunctionalInterface
	interface Action<T> {

		T run(IMAPStore store) throws Exception;
	}

	/** 방금 쓴 연결은 살아 있다고 보고 확인을 생략한다. 먼 서버는 확인 한 번에도 0.2초쯤 걸린다. */
	private static final Duration TRUSTED = Duration.ofSeconds(30);

	private static final class Slot {

		private final LoginGuard guard;

		private IMAPStore store;

		private Instant lastUsed = Instant.MIN;

		private Slot(LoginGuard guard) {
			this.guard = guard;
		}

		private boolean connected() {
			return store != null && store.isConnected();
		}
	}

	private final InstantSource clock;

	private final Map<String, Slot> slots = new ConcurrentHashMap<>();

	ImapConnections() {
		this(InstantSource.system());
	}

	ImapConnections(InstantSource clock) {
		this.clock = clock;
	}

	/** 여러 번 실행해도 결과가 같은 작업용. 방금 쓴 연결로 바로 해 보고, 안 되면 연결을 확인한 뒤 한 번 더 한다. */
	<T> T read(Account account, Action<T> action) throws Exception {
		Slot slot = slot(account);
		synchronized (slot) {
			if (slot.store != null && clock.instant().isBefore(slot.lastUsed.plus(TRUSTED))) {
				try {
					return run(slot, action);
				}
				catch (MessagingException e) {
					// 그사이 연결이 끊겼을 수 있다. 아래에서 연결을 확인하고 다시 한다.
				}
			}
			return write(account, action);
		}
	}

	<T> T write(Account account, Action<T> action) throws Exception {
		Slot slot = slot(account);
		synchronized (slot) {
			if (!slot.connected()) {
				slot.guard.beforeLogin();
				login(slot, account);
			}
			return run(slot, action);
		}
	}

	private <T> T run(Slot slot, Action<T> action) throws Exception {
		T result = action.run(slot.store);
		slot.lastUsed = clock.instant();
		return result;
	}

	/** 사용자가 "다시 시도"를 눌렀을 때 한 번 로그인한다. */
	void retry(Account account) throws MessagingException {
		Slot slot = slot(account);
		synchronized (slot) {
			if (!slot.connected()) {
				slot.guard.beforeRetry();
				login(slot, account);
			}
		}
	}

	/** 받기에 실패한 비밀번호를 보내기에도 쓰는 계정이면, 발송 서버에 또 틀린 로그인을 보내지 않게 막는다. */
	void requireSendable(Account account) throws MessagingException {
		Server imap = account.imap();
		Server smtp = account.smtp();
		if (!Objects.equals(imap.username(), smtp.username()) || !Objects.equals(imap.password(), smtp.password())) {
			return;
		}
		Slot slot = slot(account);
		synchronized (slot) {
			slot.guard.requireNoFailure();
		}
	}

	private Slot slot(Account account) {
		return slots.computeIfAbsent(account.address(), k -> new Slot(new LoginGuard(clock)));
	}

	/** 새 메일 알림처럼 오래 붙들고 있을 연결을 따로 연다. 로그인 실패 횟수는 함께 센다. 다 쓰면 부른 쪽이 닫는다. */
	IMAPStore openSeparate(Account account, Duration timeout) throws MessagingException {
		Slot slot = slot(account);
		synchronized (slot) {
			slot.guard.beforeLogin();
		}
		// 로그인하는 동안 화면의 요청을 막지 않도록 잠그지 않는다.
		try {
			IMAPStore store = connect(account, timeout);
			synchronized (slot) {
				slot.guard.succeeded();
			}
			return store;
		}
		catch (AuthenticationFailedException e) {
			synchronized (slot) {
				throw slot.guard.failed(e);
			}
		}
	}

	private static void login(Slot slot, Account account) throws MessagingException {
		try {
			slot.store = connect(account, MailSessions.TIMEOUT);
			slot.guard.succeeded();
		}
		catch (AuthenticationFailedException e) {
			throw slot.guard.failed(e);
		}
	}

	private static IMAPStore connect(Account account, Duration timeout) throws MessagingException {
		Server server = account.imap();
		IMAPStore store = (IMAPStore) MailSessions.imap(account, timeout).getStore("imap");
		store.connect(server.host(), server.port(), server.username(), server.password());
		return store;
	}

	@PreDestroy
	void close() {
		for (Slot slot : slots.values()) {
			try {
				if (slot.store != null) {
					slot.store.close();
				}
			}
			catch (MessagingException e) {
				// 종료하는 중이라 할 일이 없다.
			}
		}
	}
}
