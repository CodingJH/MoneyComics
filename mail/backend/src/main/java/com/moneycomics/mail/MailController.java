package com.moneycomics.mail;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

import com.moneycomics.mail.LoginGuard.LoginFailedException;
import com.moneycomics.mail.MailFolder.Role;
import com.moneycomics.mail.MailProperties.Account;

import jakarta.mail.AuthenticationFailedException;
import jakarta.mail.Flags.Flag;
import jakarta.mail.MessagingException;
import jakarta.mail.SendFailedException;
import jakarta.mail.internet.MimeMessage;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** 계정은 설정에 적힌 순서(0부터)로 가리킨다. */
@RestController
@RequestMapping("/api/accounts")
class MailController {

	record AccountView(int id, String address, String name) {
	}

	record Selection(String folder, List<Long> uids) {
	}

	/** savedToSent가 false면 메일은 갔지만 보낸편지함에 남기지 못한 것이다. */
	record SendResult(boolean savedToSent) {
	}

	private static final Logger log = LoggerFactory.getLogger(MailController.class);

	/** 브라우저가 본문 그림으로 보여 줘도 되는 형식. SVG는 스크립트를 담을 수 있어 뺀다. */
	private static final Set<String> IMAGES = Set.of("image/png", "image/jpeg", "image/gif", "image/webp");

	private static final Set<Role> MOVABLE = Set.of(Role.INBOX, Role.JUNK, Role.TRASH);

	private static final int MAX_PRELOAD = 10;

	private final List<Account> accounts;

	private final Mailbox mailbox;

	private final MailSender sender;

	private final ImapConnections connections;

	private final MailWatcher watcher;

	private final DomainChecker domainChecker;

	MailController(MailProperties properties, Mailbox mailbox, MailSender sender, ImapConnections connections,
			MailWatcher watcher, DomainChecker domainChecker) {
		this.accounts = properties.accounts();
		this.mailbox = mailbox;
		this.sender = sender;
		this.connections = connections;
		this.watcher = watcher;
		this.domainChecker = domainChecker;
	}

	@GetMapping
	List<AccountView> accounts() {
		return accounts.stream().map(a -> new AccountView(accounts.indexOf(a), a.address(), a.name())).toList();
	}

	@PostMapping("/{id}/login")
	void login(@PathVariable int id) throws Exception {
		connections.retry(account(id));
	}

	/** 새 메일이 오면 알려 주는 연결. 화면이 열려 있는 동안 계속 이어진다. */
	@GetMapping("/{id}/events")
	SseEmitter events(@PathVariable int id, HttpServletResponse response) throws IOException {
		// 중간에서 압축하느라 소식을 모아 두지 않게 한다.
		response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store, no-transform");
		return watcher.subscribe(account(id));
	}

	@GetMapping("/{id}/folders")
	List<MailFolder> folders(@PathVariable int id) throws Exception {
		return mailbox.folders(account(id));
	}

	@GetMapping("/{id}/messages")
	Mailbox.Page messages(@PathVariable int id, @RequestParam(defaultValue = "INBOX") String folder,
			@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "1") int page) throws Exception {
		return mailbox.messages(account(id), folder, q, page);
	}

	@GetMapping("/{id}/messages/small")
	List<Mailbox.Detail> smallMessages(@PathVariable int id, @RequestParam String folder, @RequestParam List<Long> uids)
			throws Exception {
		if (uids.size() > MAX_PRELOAD) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}
		return mailbox.smallMessages(account(id), folder, uids);
	}

	@GetMapping("/{id}/messages/{uid}")
	Mailbox.Detail message(@PathVariable int id, @PathVariable long uid, @RequestParam String folder) throws Exception {
		return mailbox.message(account(id), folder, uid);
	}

	@GetMapping("/{id}/messages/{uid}/attachments/{index}")
	ResponseEntity<byte[]> attachment(@PathVariable int id, @PathVariable long uid, @PathVariable int index,
			@RequestParam String folder) throws Exception {
		Mailbox.Download file = mailbox.attachment(account(id), folder, uid, index);
		return ResponseEntity.ok()
				.contentType(IMAGES.contains(file.type()) ? MediaType.parseMediaType(file.type()) : MediaType.APPLICATION_OCTET_STREAM)
				.header(HttpHeaders.CONTENT_DISPOSITION,
						ContentDisposition.attachment().filename(file.name(), StandardCharsets.UTF_8).build().toString())
				.body(file.content());
	}

	@PostMapping("/{id}/messages/seen")
	void seen(@PathVariable int id, @RequestParam boolean value, @RequestBody Selection selection) throws Exception {
		mailbox.setFlag(account(id), selection.folder(), selection.uids(), Flag.SEEN, value);
	}

	@PostMapping("/{id}/messages/flagged")
	void flagged(@PathVariable int id, @RequestParam boolean value, @RequestBody Selection selection) throws Exception {
		mailbox.setFlag(account(id), selection.folder(), selection.uids(), Flag.FLAGGED, value);
	}

	@PostMapping("/{id}/messages/move")
	void move(@PathVariable int id, @RequestParam Role to, @RequestBody Selection selection) throws Exception {
		if (!MOVABLE.contains(to)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}
		mailbox.move(account(id), selection.folder(), selection.uids(), to);
	}

	@PostMapping("/{id}/messages/delete")
	void delete(@PathVariable int id, @RequestBody Selection selection) throws Exception {
		mailbox.deleteForever(account(id), selection.folder(), selection.uids());
	}

	@PostMapping("/{id}/send")
	SendResult send(@PathVariable int id, @RequestParam String to, @RequestParam(defaultValue = "") String cc,
			@RequestParam(defaultValue = "") String bcc, @RequestParam(defaultValue = "") String subject,
			@RequestParam(defaultValue = "") String text, @RequestParam(required = false) List<MultipartFile> files,
			@RequestParam(required = false) String replyFolder, @RequestParam(required = false) Long replyUid)
			throws Exception {
		Account account = account(id);
		connections.requireSendable(account);
		boolean reply = replyFolder != null && replyUid != null;
		Mailbox.Thread thread = reply ? mailbox.thread(account, replyFolder, replyUid) : null;
		MimeMessage sent = sender.send(account,
				new MailSender.Draft(to, cc, bcc, subject, text, files == null ? List.of() : files), thread);
		// 여기부터는 이미 발송된 뒤다. 실패를 오류로 알리면 같은 메일을 또 보내게 되므로 따로 알린다.
		if (reply) {
			try {
				mailbox.setFlag(account, replyFolder, List.of(replyUid), Flag.ANSWERED, true);
			}
			catch (Exception e) {
				log.warn("답장 표시를 남기지 못했습니다: {}", e.toString());
			}
		}
		try {
			mailbox.saveSent(account, sent);
			return new SendResult(true);
		}
		catch (Exception e) {
			log.warn("보낸편지함에 저장하지 못했습니다: {}", e.toString());
			return new SendResult(false);
		}
	}

	@GetMapping("/{id}/domain")
	DomainChecker.Report domain(@PathVariable int id) {
		return domainChecker.check(account(id));
	}

	private Account account(int id) {
		if (id < 0 || id >= accounts.size()) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "등록되지 않은 계정입니다.");
		}
		return accounts.get(id);
	}

	@ExceptionHandler
	ProblemDetail onMailError(MessagingException e) {
		LoginFailedException login = e instanceof LoginFailedException l ? l : null;
		if (login == null || login.attempted) {
			log.warn("메일 서버 오류: {}", e.toString());
		}
		if (e instanceof AuthenticationFailedException) {
			ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY,
					"메일 서버 로그인에 실패했습니다. IMAP/SMTP 사용 설정과 비밀번호(2단계 인증을 쓰면 앱 비밀번호)를 확인해 주세요.");
			if (login != null) {
				problem.setProperty("login", login.state);
			}
			return problem;
		}
		if (e instanceof SendFailedException) {
			return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT,
					"발송 서버가 메일을 거부했습니다. " + reason(e));
		}
		return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, "메일 서버와 통신하지 못했습니다. 잠시 뒤 다시 시도해 주세요.");
	}

	private static String reason(MessagingException e) {
		Exception cause = e;
		while (cause instanceof MessagingException m && m.getNextException() != null) {
			cause = m.getNextException();
		}
		return cause.getMessage() == null ? "" : cause.getMessage().strip();
	}
}
