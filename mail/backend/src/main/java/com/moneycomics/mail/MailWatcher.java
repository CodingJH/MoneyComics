package com.moneycomics.mail;

import java.io.IOException;
import java.time.Duration;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import com.moneycomics.mail.LoginGuard.LoginFailedException;
import com.moneycomics.mail.MailProperties.Account;

import jakarta.mail.Folder;
import jakarta.mail.MessagingException;
import jakarta.mail.event.MessageCountAdapter;
import jakarta.mail.event.MessageCountEvent;
import org.eclipse.angus.mail.imap.IMAPFolder;
import org.eclipse.angus.mail.imap.IMAPStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 받은편지함에 새 메일이 오면 메일 서버가 먼저 알려 주게 하고(IMAP IDLE), 그 소식을 열려 있는 화면에 전한다.
 * 알림용 연결은 계정마다 하나이고, 보고 있는 화면이 없으면 끊는다.
 */
@Component
class MailWatcher {

	/** 보고 있는 화면 하나. 더는 받을 수 없으면 IOException을 던진다. */
	@FunctionalInterface
	interface Listener {

		void send(String event) throws IOException;
	}

	/**
	 * @param tick 화면이 아직 열려 있는지 확인하는 간격
	 * @param keepAlive 알림용 연결이 끊기지 않게 말을 거는 간격. 이보다 조금 더 오래 답이 없으면 끊긴 것으로 본다.
	 * @param reconnect 잘 쓰던 연결이 끊겼을 때 다시 연결하기까지 기다리는 시간
	 * @param retry 연결하지 못했거나 금방 끊겼을 때 기다리는 시간
	 */
	record Timing(Duration tick, Duration keepAlive, Duration reconnect, Duration retry) {
	}

	static final String NEW_MAIL = "new-mail";

	static final String PING = "ping";

	private static final Logger log = LoggerFactory.getLogger(MailWatcher.class);

	private final ImapConnections connections;

	private final Timing timing;

	private final Map<String, Watch> watches = new HashMap<>();

	/** 화면이 끊겨 전하지 못한 소식. 다시 연결되면 전한다. */
	private final Map<String, Set<String>> undelivered = new HashMap<>();

	private final Set<SseEmitter> emitters = new CopyOnWriteArraySet<>();

	private final ScheduledExecutorService ticker = Executors
			.newSingleThreadScheduledExecutor(Thread.ofPlatform().daemon().name("mail-watch-tick").factory());

	@Autowired
	MailWatcher(ImapConnections connections) {
		this(connections, new Timing(Duration.ofSeconds(20), Duration.ofMinutes(2), Duration.ofSeconds(5), Duration.ofMinutes(1)));
	}

	MailWatcher(ImapConnections connections, Timing timing) {
		this.connections = connections;
		this.timing = timing;
		long tick = timing.tick().toMillis();
		ticker.scheduleWithFixedDelay(this::tick, tick, tick, TimeUnit.MILLISECONDS);
	}

	SseEmitter subscribe(Account account) throws IOException {
		SseEmitter emitter = new SseEmitter(0L);
		Listener listener = event -> emitter.send(SseEmitter.event().name(event).data(""));
		Runnable remove = () -> {
			emitters.remove(emitter);
			unlisten(account, listener);
		};
		emitter.onCompletion(remove);
		emitter.onTimeout(remove);
		emitter.onError(e -> remove.run());
		emitters.add(emitter);
		listener.send(PING);
		listen(account, listener);
		return emitter;
	}

	synchronized void listen(Account account, Listener listener) {
		Watch watch = watches.computeIfAbsent(account.address(), k -> new Watch(account));
		watch.listeners.add(listener);
		Set<String> events = undelivered.remove(account.address());
		if (events != null) {
			events.forEach(watch::send);
		}
	}

	/** 이 계정을 보고 있는 모든 화면에 소식을 전한다. */
	synchronized void tell(Account account, String event) {
		Watch watch = watches.get(account.address());
		if (watch != null) {
			watch.send(event);
		}
		if (watch == null || watch.listeners.isEmpty()) {
			undelivered.computeIfAbsent(account.address(), k -> new LinkedHashSet<>()).add(event);
		}
	}

	synchronized void unlisten(Account account, Listener listener) {
		Watch watch = watches.get(account.address());
		if (watch != null) {
			watch.listeners.remove(listener);
		}
	}

	/** 새로 고침할 때마다 다시 로그인하지 않도록, 화면이 닫혀도 다음 차례까지는 연결을 남겨 둔다. */
	private void tick() {
		List<Watch> current;
		synchronized (this) {
			watches.values().removeIf(watch -> {
				if (watch.listeners.isEmpty()) {
					watch.stop();
					return true;
				}
				return false;
			});
			current = List.copyOf(watches.values());
		}
		for (Watch watch : current) {
			watch.send(PING);
			watch.keepAlive();
		}
	}

	/** 열려 있는 화면 연결을 먼저 닫아야 서버가 기다리지 않고 꺼진다. */
	@EventListener(ContextClosedEvent.class)
	void close() {
		ticker.shutdownNow();
		synchronized (this) {
			watches.values().forEach(Watch::stop);
			watches.clear();
		}
		emitters.forEach(SseEmitter::complete);
	}

	private final class Watch {

		private final Account account;

		private final Set<Listener> listeners = new CopyOnWriteArraySet<>();

		private final Thread thread;

		private volatile boolean stopped;

		private volatile IMAPStore store;

		private volatile IMAPFolder inbox;

		private volatile long quietSince;

		private volatile boolean checking;

		private Watch(Account account) {
			this.account = account;
			this.thread = Thread.ofPlatform().daemon().name("mail-watch").start(this::run);
		}

		private void run() {
			boolean missed = false;
			while (!stopped) {
				Duration wait = timing.retry();
				long started = System.nanoTime();
				try {
					store = connections.openSeparate(account, timing.keepAlive().plus(timing.keepAlive().dividedBy(4)));
					if (!store.hasCapability("IDLE")) {
						log.info("{}: 메일 서버가 새 메일 알림을 지원하지 않아 1분마다 확인합니다.", account);
						return;
					}
					watchInbox(missed);
				}
				catch (LoginFailedException e) {
					if (e.attempted) {
						log.warn("새 메일 알림 연결의 로그인에 실패했습니다: {}", e.getMessage());
					}
				}
				catch (MessagingException | RuntimeException e) {
					if (!stopped) {
						log.info("새 메일 알림 연결이 끊겨 다시 연결합니다: {}", e.toString());
					}
					// 연결되자마자 끊기는 서버에 계속 로그인하지 않도록, 한동안 잘 쓰던 연결일 때만 서두른다.
					if (System.nanoTime() - started > timing.retry().toNanos()) {
						wait = timing.reconnect();
					}
				}
				finally {
					disconnect();
				}
				missed = true;
				try {
					if (!stopped) {
						Thread.sleep(wait);
					}
				}
				catch (InterruptedException e) {
					return;
				}
			}
		}

		private void watchInbox(boolean missed) throws MessagingException {
			IMAPFolder folder = (IMAPFolder) store.getFolder("INBOX");
			folder.open(Folder.READ_ONLY);
			folder.addMessageCountListener(new MessageCountAdapter() {
				@Override
				public void messagesAdded(MessageCountEvent e) {
					send(NEW_MAIL);
				}
			});
			quietSince = System.nanoTime();
			inbox = folder;
			if (missed) {
				// 끊겨 있던 사이에 온 메일이 있을 수 있다.
				send(NEW_MAIL);
			}
			while (!stopped) {
				folder.idle();
			}
		}

		private void send(String event) {
			for (Listener listener : listeners) {
				try {
					listener.send(event);
				}
				catch (IOException | IllegalStateException e) {
					listeners.remove(listener);
				}
			}
		}

		/** 답이 늦어도 다른 계정을 막지 않게 따로 실행한다. */
		private void keepAlive() {
			IMAPFolder folder = inbox;
			if (folder == null || checking || System.nanoTime() - quietSince < timing.keepAlive().toNanos()) {
				return;
			}
			checking = true;
			Thread.ofPlatform().daemon().name("mail-watch-check").start(() -> {
				try {
					folder.doCommand(protocol -> {
						protocol.noop();
						return null;
					});
					quietSince = System.nanoTime();
				}
				catch (MessagingException | RuntimeException e) {
					// 끊긴 연결은 기다리던 쪽에서 알아차리고 다시 연결한다.
				}
				finally {
					checking = false;
				}
			});
		}

		private void stop() {
			stopped = true;
			thread.interrupt();
			Thread.ofPlatform().daemon().start(this::disconnect);
		}

		private void disconnect() {
			IMAPStore open = store;
			inbox = null;
			store = null;
			if (open != null) {
				try {
					open.close();
				}
				catch (MessagingException e) {
					// 이미 끊긴 연결이다.
				}
			}
		}
	}
}
