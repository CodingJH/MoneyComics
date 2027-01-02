package com.moneycomics.mail;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.moneycomics.mail.MailProperties.Account;

import jakarta.annotation.PreDestroy;
import jakarta.mail.Flags.Flag;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Component;

/** 발송이 끝난 뒤의 정리(보낸편지함 저장, 답장함 표시)를 뒤에서 한다. 화면은 기다리지 않고, 결과만 소식으로 받는다. */
@Component
class AfterSend {

	static final String DONE = "changed";

	static final String NOT_SAVED = "not-saved";

	private static final Logger log = LoggerFactory.getLogger(AfterSend.class);

	private final Mailbox mailbox;

	private final MailWatcher watcher;

	private final ExecutorService worker = Executors
			.newSingleThreadExecutor(Thread.ofPlatform().name("mail-after-send").factory());

	AfterSend(Mailbox mailbox, MailWatcher watcher) {
		this.mailbox = mailbox;
		this.watcher = watcher;
	}

	/** replyUid가 null이면 답장이 아니라 새 메일이다. */
	void finish(Account account, MimeMessage sent, String replyFolder, Long replyUid) {
		worker.execute(() -> {
			boolean saved = false;
			try {
				mailbox.saveSent(account, sent);
				saved = true;
			}
			catch (Exception e) {
				log.warn("보낸편지함에 저장하지 못했습니다: {}", e.toString());
			}
			if (replyUid != null) {
				try {
					mailbox.setFlag(account, replyFolder, List.of(replyUid), Flag.ANSWERED, true);
				}
				catch (Exception e) {
					log.warn("답장 표시를 남기지 못했습니다: {}", e.toString());
				}
			}
			watcher.tell(account, saved ? DONE : NOT_SAVED);
		});
	}

	/** 프로그램을 끌 때 하던 저장은 마치고 끝낸다. */
	@PreDestroy
	void close() throws InterruptedException {
		worker.shutdown();
		worker.awaitTermination(20, TimeUnit.SECONDS);
	}
}
