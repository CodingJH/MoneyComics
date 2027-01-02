package com.moneycomics.mail;

import java.io.InputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.moneycomics.mail.MailFolder.Role;
import com.moneycomics.mail.MailProperties.Account;
import com.moneycomics.mail.MessageParser.Attachment;
import com.moneycomics.mail.MessageParser.Body;
import com.moneycomics.mail.MessageParser.Person;

import jakarta.mail.FetchProfile;
import jakarta.mail.Flags;
import jakarta.mail.Flags.Flag;
import jakarta.mail.Folder;
import jakarta.mail.FolderNotFoundException;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Part;
import jakarta.mail.UIDFolder;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.search.AndTerm;
import jakarta.mail.search.BodyTerm;
import jakarta.mail.search.FlagTerm;
import jakarta.mail.search.FromStringTerm;
import jakarta.mail.search.HeaderTerm;
import jakarta.mail.search.OrTerm;
import jakarta.mail.search.RecipientStringTerm;
import jakarta.mail.search.SearchTerm;
import jakarta.mail.search.SubjectTerm;
import org.eclipse.angus.mail.imap.IMAPFolder;
import org.eclipse.angus.mail.imap.IMAPStore;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** 메일 서버(IMAP)에 있는 편지함을 읽고 정리한다. 메일을 따로 저장하지 않는다. */
@Service
class Mailbox {

	record Summary(long uid, String subject, List<Person> from, List<Person> to, Instant date, boolean seen,
			boolean flagged, boolean answered, boolean attached) {
	}

	record Page(List<Summary> items, int total, int page, int size) {
	}

	record Detail(Summary summary, List<Person> cc, List<Person> replyTo, String text, String html,
			List<Attachment> attachments) {
	}

	record Download(String name, String type, byte[] content) {
	}

	/** 답장이 원래 메일과 한 대화로 묶이게 하는 헤더 값. */
	record Thread(String messageId, String references) {
	}

	private static final int PAGE_SIZE = 30;

	/** 이보다 작은 메일은 통째로 한 번에 받는다. 먼 서버에서는 나눠 받을 때마다 0.2초씩 더 걸린다. */
	private static final int SMALL_BYTES = 100 * 1024;

	private static final SearchTerm NOT_DELETED = new FlagTerm(new Flags(Flag.DELETED), false);

	private static final int MAX_THREADS = 500;

	/** 읽은 메일의 대화 정보. 답장할 때 서버에 다시 묻지 않는다. */
	private final Map<String, Thread> threads = Collections.synchronizedMap(new LinkedHashMap<>() {
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, Thread> eldest) {
			return size() > MAX_THREADS;
		}
	});

	private final ImapConnections connections;

	Mailbox(ImapConnections connections) {
		this.connections = connections;
	}

	List<MailFolder> folders(Account account) throws Exception {
		return connections.read(account, store -> {
			List<MailFolder> result = new ArrayList<>();
			for (IMAPFolder folder : selectable(store)) {
				Role role = Role.of(folder);
				String label = role == Role.OTHER ? folder.getFullName() : role.label;
				int unread = role == Role.INBOX || role == Role.JUNK || role == Role.OTHER
						? Math.max(0, folder.getUnreadMessageCount()) : 0;
				result.add(new MailFolder(folder.getFullName(), label, role, unread));
			}
			result.sort(Comparator.comparing(MailFolder::role).thenComparing(MailFolder::label));
			return result;
		});
	}

	Page messages(Account account, String folderId, String q, int page) throws Exception {
		String query = q.strip();
		SearchTerm term = query.isEmpty() ? NOT_DELETED : new AndTerm(NOT_DELETED, new OrTerm(new SearchTerm[] {
				new SubjectTerm(query), new FromStringTerm(query),
				new RecipientStringTerm(Message.RecipientType.TO, query), new BodyTerm(query) }));
		return connections.read(account, store -> inFolder(store, folderId, Folder.READ_ONLY, folder -> {
			Message[] found = folder.search(term);
			int current = Math.max(1, page);
			int end = (int) Math.max(0, found.length - (current - 1L) * PAGE_SIZE);
			Message[] slice = Arrays.copyOfRange(found, Math.max(0, end - PAGE_SIZE), end);
			folder.fetch(slice, listProfile());
			List<Summary> items = new ArrayList<>();
			for (Message message : slice) {
				items.add(summary(folder, message));
			}
			Collections.reverse(items);
			return new Page(items, found.length, current, PAGE_SIZE);
		}));
	}

	Detail message(Account account, String folderId, long uid) throws Exception {
		return connections.read(account, store -> inFolder(store, folderId, Folder.READ_ONLY, folder -> {
			return details(account, folder, new Message[] { find(folder, uid) }, true).getFirst();
		}));
	}

	/** 화면이 미리 받아 둘 메일들. 없는 메일과 큰 메일은 빼고 돌려준다. 읽음 표시는 하지 않는다. */
	List<Detail> smallMessages(Account account, String folderId, List<Long> uids) throws Exception {
		return connections.read(account, store -> inFolder(store, folderId, Folder.READ_ONLY,
				folder -> details(account, folder, find(folder, uids), false)));
	}

	private List<Detail> details(Account account, IMAPFolder folder, Message[] messages, boolean includeLarge)
			throws Exception {
		folder.fetch(messages, listProfile());
		List<Message> small = new ArrayList<>();
		List<Message> chosen = new ArrayList<>();
		List<Summary> summaries = new ArrayList<>();
		for (Message message : messages) {
			boolean isSmall = message.getSize() <= SMALL_BYTES;
			if (isSmall) {
				small.add(message);
			}
			if (isSmall || includeLarge) {
				chosen.add(message);
				summaries.add(summary(folder, message));
			}
		}
		FetchProfile whole = new FetchProfile();
		whole.add(IMAPFolder.FetchProfileItem.MESSAGE);
		folder.fetch(small.toArray(Message[]::new), whole);
		for (Message message : small) {
			threads.put(threadKey(account, folder.getFullName(), folder.getUID(message)), thread(message));
		}
		List<Detail> result = new ArrayList<>();
		for (int i = 0; i < chosen.size(); i++) {
			Message message = chosen.get(i);
			Body body = MessageParser.parse(message);
			result.add(new Detail(summaries.get(i), MessageParser.people(message.getRecipients(Message.RecipientType.CC)),
					MessageParser.people(message.getReplyTo()), body.text(), body.html(), body.attachments()));
		}
		return result;
	}

	private static FetchProfile listProfile() {
		FetchProfile profile = new FetchProfile();
		profile.add(FetchProfile.Item.ENVELOPE);
		profile.add(FetchProfile.Item.FLAGS);
		profile.add(FetchProfile.Item.CONTENT_INFO);
		profile.add(UIDFolder.FetchProfileItem.UID);
		return profile;
	}

	Download attachment(Account account, String folderId, long uid, int index) throws Exception {
		return connections.read(account, store -> inFolder(store, folderId, Folder.READ_ONLY, folder -> {
			List<Part> leaves = MessageParser.leaves(find(folder, uid));
			if (index < 0 || index >= leaves.size()) {
				throw notFound();
			}
			Part part = leaves.get(index);
			try (InputStream in = part.getInputStream()) {
				return new Download(MessageParser.fileName(part, index), MessageParser.type(part), in.readAllBytes());
			}
		}));
	}

	Thread thread(Account account, String folderId, long uid) throws Exception {
		Thread known = threads.get(threadKey(account, folderId, uid));
		return known != null ? known : connections.read(account,
				store -> inFolder(store, folderId, Folder.READ_ONLY, folder -> thread(find(folder, uid))));
	}

	private static Thread thread(Message message) throws MessagingException {
		MimeMessage mime = (MimeMessage) message;
		return new Thread(mime.getMessageID(), mime.getHeader("References", " "));
	}

	private static String threadKey(Account account, String folderId, long uid) {
		return account.address() + "\n" + folderId + "\n" + uid;
	}

	void setFlag(Account account, String folderId, List<Long> uids, Flag flag, boolean value) throws Exception {
		connections.read(account, store -> inFolder(store, folderId, Folder.READ_WRITE, folder -> {
			folder.setFlags(find(folder, uids), new Flags(flag), value);
			return null;
		}));
	}

	void move(Account account, String folderId, List<Long> uids, Role to) throws Exception {
		connections.write(account, store -> {
			IMAPFolder target = byRole(store, to);
			return inFolder(store, folderId, Folder.READ_WRITE, folder -> {
				Message[] messages = find(folder, uids);
				if (messages.length == 0 || target.getFullName().equals(folder.getFullName())) {
					return null;
				}
				if (store.hasCapability("MOVE")) {
					folder.moveMessages(messages, target);
				}
				else {
					folder.copyMessages(messages, target);
					remove(store, folder, messages);
				}
				return null;
			});
		});
	}

	/** 되돌릴 수 없으므로 휴지통과 스팸함에서만 한다. */
	void deleteForever(Account account, String folderId, List<Long> uids) throws Exception {
		connections.write(account, store -> inFolder(store, folderId, Folder.READ_WRITE, folder -> {
			Role role = Role.of(folder);
			if (role != Role.TRASH && role != Role.JUNK) {
				throw new ResponseStatusException(HttpStatus.CONFLICT, "휴지통과 스팸함의 메일만 완전히 지울 수 있습니다.");
			}
			Message[] messages = find(folder, uids);
			if (messages.length > 0) {
				remove(store, folder, messages);
			}
			return null;
		}));
	}

	/** 보낸 메일을 보낸편지함에 남긴다. 발송 서버가 이미 저장했으면(Gmail 등) 또 넣지 않는다. */
	void saveSent(Account account, MimeMessage message) throws Exception {
		connections.write(account, store -> {
			IMAPFolder sent = byRole(store, Role.SENT);
			boolean saved = inFolder(store, sent.getFullName(), Folder.READ_ONLY,
					folder -> folder.search(new HeaderTerm("Message-ID", message.getMessageID())).length > 0);
			if (!saved) {
				message.setFlag(Flag.SEEN, true);
				sent.appendMessages(new Message[] { message });
			}
			return null;
		});
	}

	/**
	 * 지정한 메일만 골라 지울 수 없는 서버(UIDPLUS 없음)에서는 삭제 표시만 남긴다.
	 * 전체 비우기를 하면 다른 프로그램이 표시해 둔 메일까지 사라지기 때문이다. 표시된 메일은 목록에 나오지 않는다.
	 */
	private static void remove(IMAPStore store, IMAPFolder folder, Message[] messages) throws MessagingException {
		folder.setFlags(messages, new Flags(Flag.DELETED), true);
		if (store.hasCapability("UIDPLUS")) {
			folder.expunge(messages);
		}
	}

	private static List<IMAPFolder> selectable(IMAPStore store) throws MessagingException {
		List<IMAPFolder> result = new ArrayList<>();
		for (Folder folder : store.getDefaultFolder().list("*")) {
			if ((folder.getType() & Folder.HOLDS_MESSAGES) != 0) {
				result.add((IMAPFolder) folder);
			}
		}
		return result;
	}

	private static IMAPFolder byRole(IMAPStore store, Role role) throws MessagingException {
		for (IMAPFolder folder : selectable(store)) {
			if (Role.of(folder) == role) {
				return folder;
			}
		}
		String name = switch (role) {
			case SENT -> "Sent";
			case JUNK -> "Junk";
			case TRASH -> "Trash";
			default -> throw notFound();
		};
		IMAPFolder created = (IMAPFolder) store.getFolder(name);
		if (!created.create(Folder.HOLDS_MESSAGES)) {
			throw new MessagingException("cannot create folder " + name);
		}
		return created;
	}

	@FunctionalInterface
	private interface FolderAction<T> {

		T run(IMAPFolder folder) throws Exception;
	}

	private static <T> T inFolder(IMAPStore store, String id, int mode, FolderAction<T> action) throws Exception {
		IMAPFolder folder = (IMAPFolder) store.getFolder(id);
		try {
			folder.open(mode);
		}
		catch (FolderNotFoundException e) {
			throw notFound();
		}
		try {
			return action.run(folder);
		}
		finally {
			if (folder.isOpen()) {
				folder.close(false);
			}
		}
	}

	private static Message find(IMAPFolder folder, long uid) throws MessagingException {
		Message message = folder.getMessageByUID(uid);
		if (message == null) {
			throw notFound();
		}
		return message;
	}

	private static Message[] find(IMAPFolder folder, List<Long> uids) throws MessagingException {
		long[] ids = uids.stream().mapToLong(Long::longValue).toArray();
		return Arrays.stream(folder.getMessagesByUID(ids)).filter(Objects::nonNull).toArray(Message[]::new);
	}

	private static Summary summary(IMAPFolder folder, Message message) throws MessagingException {
		Date date = message.getSentDate() != null ? message.getSentDate() : message.getReceivedDate();
		return new Summary(folder.getUID(message), message.getSubject() == null ? "" : message.getSubject(),
				MessageParser.people(message.getFrom()),
				MessageParser.people(message.getRecipients(Message.RecipientType.TO)),
				date == null ? null : date.toInstant(), message.isSet(Flag.SEEN), message.isSet(Flag.FLAGGED),
				message.isSet(Flag.ANSWERED), message.isMimeType("multipart/mixed"));
	}

	private static ResponseStatusException notFound() {
		return new ResponseStatusException(HttpStatus.NOT_FOUND, "메일이나 편지함을 찾을 수 없습니다.");
	}
}
