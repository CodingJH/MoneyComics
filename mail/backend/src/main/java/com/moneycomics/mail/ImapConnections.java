package com.moneycomics.mail;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.moneycomics.mail.MailProperties.Account;
import com.moneycomics.mail.MailProperties.Server;

import jakarta.annotation.PreDestroy;
import jakarta.mail.FolderClosedException;
import jakarta.mail.MessagingException;
import jakarta.mail.StoreClosedException;
import org.eclipse.angus.mail.imap.IMAPStore;

import org.springframework.stereotype.Component;

/** 계정마다 IMAP 연결 하나를 열어 두고 차례로 쓴다. 요청마다 새로 로그인하면 느리고 서버의 접속 제한에 걸린다. */
@Component
class ImapConnections {

	@FunctionalInterface
	interface Action<T> {

		T run(IMAPStore store) throws Exception;
	}

	private static final class Slot {

		private IMAPStore store;
	}

	private final Map<String, Slot> slots = new ConcurrentHashMap<>();

	/** 여러 번 실행해도 결과가 같은 작업용. 도중에 연결이 끊기면 다시 연결해 한 번 더 한다. */
	<T> T read(Account account, Action<T> action) throws Exception {
		try {
			return write(account, action);
		}
		catch (FolderClosedException | StoreClosedException e) {
			return write(account, action);
		}
	}

	<T> T write(Account account, Action<T> action) throws Exception {
		Slot slot = slots.computeIfAbsent(account.address(), k -> new Slot());
		synchronized (slot) {
			if (slot.store == null || !slot.store.isConnected()) {
				slot.store = connect(account);
			}
			return action.run(slot.store);
		}
	}

	private static IMAPStore connect(Account account) throws MessagingException {
		Server server = account.imap();
		IMAPStore store = (IMAPStore) MailSessions.imap(account).getStore("imap");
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
