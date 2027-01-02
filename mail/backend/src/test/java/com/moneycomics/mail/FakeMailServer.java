package com.moneycomics.mail;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import jakarta.mail.Address;
import jakarta.mail.Header;
import jakarta.mail.Message;
import jakarta.mail.Multipart;
import jakarta.mail.Session;
import jakarta.mail.internet.ContentDisposition;
import jakarta.mail.internet.ContentType;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimePart;
import jakarta.mail.internet.ParameterList;

/**
 * 테스트용 가짜 메일 서버. 이 앱이 쓰는 만큼의 IMAP과 SMTP만 흉내 내고, 메일은 메모리에만 둔다. 외부로 보내지 않는다.
 */
class FakeMailServer implements AutoCloseable {

	static final String PASSWORD = "test-password";

	static final class Mail {

		final long uid;

		final Set<String> flags = new LinkedHashSet<>();

		final byte[] raw;

		final MimeMessage parsed;

		Mail(long uid, byte[] raw) {
			this.uid = uid;
			this.raw = raw;
			this.parsed = parse(raw);
		}
	}

	static final class Box {

		final String attribute;

		final List<Mail> mails = new ArrayList<>();

		long nextUid = 1;

		Box(String attribute) {
			this.attribute = attribute;
		}

		Mail add(byte[] raw) {
			Mail mail = new Mail(nextUid++, raw);
			mails.add(mail);
			return mail;
		}
	}

	record Delivery(String from, List<String> to, byte[] raw) {
	}

	final Map<String, Box> boxes = Collections.synchronizedMap(new LinkedHashMap<>());

	final List<Delivery> deliveries = Collections.synchronizedList(new ArrayList<>());

	volatile String capabilities = "IMAP4rev1 MOVE UIDPLUS IDLE";

	/** true면 연결은 둔 채 아무 답도 하지 않는다. 인터넷이 소리 없이 끊긴 상황이다. 새 연결이 오면 풀린다. */
	volatile boolean silent;

	/** 새 메일 소식을 기다리는(IDLE) 연결들. */
	private final List<OutputStream> idlers = Collections.synchronizedList(new ArrayList<>());

	volatile int logins;

	/** true면 메일을 편지함에 저장하지 못하는 상황을 흉내 낸다. */
	volatile boolean full;

	/** 지금까지 받은 IMAP 명령 수. 먼 서버에서는 이 수가 곧 기다리는 시간이다. */
	volatile int commands;

	volatile String password = PASSWORD;

	private final List<Socket> sockets = Collections.synchronizedList(new ArrayList<>());

	private final ServerSocket imap;

	private final ServerSocket smtp;

	FakeMailServer(int imapPort, int smtpPort) throws IOException {
		boxes.put("INBOX", new Box(""));
		boxes.put("Sent", new Box("\\Sent"));
		boxes.put("Drafts", new Box("\\Drafts"));
		boxes.put("Junk", new Box("\\Junk"));
		boxes.put("Trash", new Box("\\Trash"));
		imap = new ServerSocket(imapPort, 50, InetAddress.getLoopbackAddress());
		smtp = new ServerSocket(smtpPort, 50, InetAddress.getLoopbackAddress());
		accept(imap, this::serveImap);
		accept(smtp, this::serveSmtp);
	}

	int imapPort() {
		return imap.getLocalPort();
	}

	int smtpPort() {
		return smtp.getLocalPort();
	}

	Mail receive(String raw) {
		return receive(raw.replace("\r\n", "\n").replace("\n", "\r\n").getBytes(StandardCharsets.UTF_8));
	}

	private Mail receive(byte[] raw) {
		Mail mail = boxes.get("INBOX").add(raw);
		for (OutputStream out : List.copyOf(idlers)) {
			try {
				send(out, "* " + boxes.get("INBOX").mails.size() + " EXISTS");
			}
			catch (IOException e) {
				idlers.remove(out);
			}
		}
		return mail;
	}

	int idling() {
		return idlers.size();
	}

	void dropConnections() throws IOException {
		for (Socket socket : List.copyOf(sockets)) {
			socket.close();
		}
		sockets.clear();
	}

	@Override
	public void close() throws IOException {
		imap.close();
		smtp.close();
		dropConnections();
	}

	static MimeMessage parse(byte[] raw) {
		try {
			return new MimeMessage(Session.getInstance(new java.util.Properties()), new ByteArrayInputStream(raw));
		}
		catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	private interface Handler {

		void serve(InputStream in, OutputStream out) throws Exception;
	}

	private void accept(ServerSocket server, Handler handler) {
		Thread.ofVirtual().start(() -> {
			while (!server.isClosed()) {
				try {
					Socket socket = server.accept();
					sockets.add(socket);
					Thread.ofVirtual().start(() -> {
						try (socket) {
							handler.serve(new BufferedInputStream(socket.getInputStream()), socket.getOutputStream());
						}
						catch (IOException e) {
							// 연결이 끊겼다.
						}
						catch (Exception e) {
							e.printStackTrace();
						}
					});
				}
				catch (IOException e) {
					return;
				}
			}
		});
	}

	// ---- SMTP

	private void serveSmtp(InputStream in, OutputStream out) throws Exception {
		send(out, "220 fake");
		String from = "";
		List<String> to = new ArrayList<>();
		for (String line = readLine(in); line != null; line = readLine(in)) {
			String upper = line.toUpperCase(Locale.ROOT);
			if (upper.startsWith("EHLO")) {
				send(out, "250-fake");
				send(out, "250 AUTH PLAIN");
			}
			else if (upper.startsWith("AUTH PLAIN")) {
				String token = line.length() > 11 ? line.substring(11) : ask(in, out);
				String decoded = new String(java.util.Base64.getDecoder().decode(token), StandardCharsets.UTF_8);
				send(out, decoded.endsWith("\0" + password) ? "235 ok" : "535 5.7.8 bad credentials");
			}
			else if (upper.startsWith("MAIL FROM:")) {
				from = line.substring(line.indexOf('<') + 1, line.indexOf('>'));
				to.clear();
				send(out, "250 ok");
			}
			else if (upper.startsWith("RCPT TO:")) {
				String address = line.substring(line.indexOf('<') + 1, line.indexOf('>'));
				if (address.startsWith("nobody@")) {
					send(out, "550 5.1.1 no such user");
				}
				else {
					to.add(address);
					send(out, "250 ok");
				}
			}
			else if (upper.equals("DATA")) {
				send(out, "354 go");
				ByteArrayOutputStream data = new ByteArrayOutputStream();
				for (String l = readLine(in); l != null && !l.equals("."); l = readLine(in)) {
					data.write(((l.startsWith(".") ? l.substring(1) : l) + "\r\n").getBytes(StandardCharsets.ISO_8859_1));
				}
				deliveries.add(new Delivery(from, List.copyOf(to), data.toByteArray()));
				if (to.contains(from)) {
					receive(data.toByteArray());
				}
				send(out, "250 queued");
			}
			else if (upper.equals("QUIT")) {
				send(out, "221 bye");
				return;
			}
			else {
				send(out, "250 ok");
			}
		}
	}

	private static String ask(InputStream in, OutputStream out) throws IOException {
		send(out, "334 ");
		return readLine(in);
	}

	// ---- IMAP

	private void serveImap(InputStream in, OutputStream out) throws Exception {
		silent = false;
		send(out, "* OK fake");
		Box box = null;
		for (List<String> t = readCommand(in, out); t != null; t = readCommand(in, out)) {
			commands++;
			String tag = t.get(0);
			String command = t.get(1).toUpperCase(Locale.ROOT);
			if (command.equals("IDLE")) {
				send(out, "+ idling");
				idlers.add(out);
				String line;
				try {
					line = readLine(in);
				}
				finally {
					idlers.remove(out);
				}
				if (line == null) {
					return;
				}
				while (silent) {
					Thread.sleep(10);
				}
				send(out, tag + " OK done");
				continue;
			}
			List<String> args = new ArrayList<>(t.subList(2, t.size()));
			boolean byUid = command.equals("UID");
			if (byUid) {
				command = args.removeFirst().toUpperCase(Locale.ROOT);
			}
			String done = "OK done";
			synchronized (boxes) {
				switch (command) {
					case "CAPABILITY" -> send(out, "* CAPABILITY " + capabilities);
					case "LOGIN" -> {
						logins++;
						done = args.get(1).equals(password) ? done : "NO [AUTHENTICATIONFAILED] bad credentials";
					}
					case "LIST" -> list(out, args.get(1));
					case "STATUS" -> {
						Box b = boxes.get(args.get(0));
						long unseen = b.mails.stream().filter(m -> !m.flags.contains("\\Seen")).count();
						send(out, "* STATUS " + quote(args.get(0)) + " (MESSAGES " + b.mails.size() + " RECENT 0 UNSEEN " + unseen
								+ " UIDNEXT " + b.nextUid + " UIDVALIDITY 1)");
					}
					case "SELECT", "EXAMINE" -> {
						box = boxes.get(args.get(0));
						if (box == null) {
							done = "NO no such folder";
							break;
						}
						send(out, "* " + box.mails.size() + " EXISTS");
						send(out, "* 0 RECENT");
						send(out, "* FLAGS (\\Seen \\Answered \\Flagged \\Deleted \\Draft)");
						send(out, "* OK [PERMANENTFLAGS (\\Seen \\Answered \\Flagged \\Deleted \\Draft \\*)] ok");
						send(out, "* OK [UIDVALIDITY 1] ok");
						send(out, "* OK [UIDNEXT " + box.nextUid + "] ok");
						done = command.equals("SELECT") ? "OK [READ-WRITE] done" : "OK [READ-ONLY] done";
					}
					case "CREATE" -> boxes.put(args.get(0), new Box(""));
					case "SEARCH" -> search(out, box, args, byUid);
					case "FETCH" -> fetch(out, box, args, byUid);
					case "STORE" -> store(out, box, args, byUid);
					case "COPY", "MOVE" -> {
						List<Mail> chosen = select(box, args.get(0), byUid);
						for (Mail mail : chosen) {
							boxes.get(args.get(1)).add(mail.raw).flags.addAll(mail.flags);
						}
						if (command.equals("MOVE")) {
							expunge(out, box, chosen);
						}
					}
					case "EXPUNGE" -> {
						List<Mail> chosen = byUid ? select(box, args.get(0), true) : List.copyOf(box.mails);
						expunge(out, box, chosen.stream().filter(m -> m.flags.contains("\\Deleted")).toList());
					}
					case "APPEND" -> {
						if (full) {
							done = "NO [OVERQUOTA] mailbox is full";
							break;
						}
						Mail mail = boxes.get(args.get(0)).add(args.getLast().getBytes(StandardCharsets.ISO_8859_1));
						args.stream().filter(a -> a.startsWith("\\")).forEach(mail.flags::add);
					}
					case "NOOP", "CLOSE", "UNSELECT" -> {
					}
					case "LOGOUT" -> send(out, "* BYE");
					default -> done = "BAD unknown command " + command;
				}
			}
			send(out, tag + " " + done);
			if (command.equals("LOGOUT")) {
				return;
			}
		}
	}

	private void list(OutputStream out, String pattern) throws IOException {
		for (Map.Entry<String, Box> e : boxes.entrySet()) {
			if (pattern.equals("*") || pattern.equals("%") || pattern.equalsIgnoreCase(e.getKey())) {
				send(out, "* LIST (\\HasNoChildren " + e.getValue().attribute + ") \"/\" " + quote(e.getKey()));
			}
		}
	}

	private static void expunge(OutputStream out, Box box, List<Mail> mails) throws IOException {
		for (Mail mail : mails) {
			send(out, "* " + (box.mails.indexOf(mail) + 1) + " EXPUNGE");
			box.mails.remove(mail);
		}
	}

	private static void store(OutputStream out, Box box, List<String> args, boolean byUid) throws IOException {
		List<String> flags = args.stream().filter(a -> a.startsWith("\\")).toList();
		for (Mail mail : select(box, args.get(0), byUid)) {
			if (args.get(1).startsWith("-")) {
				flags.forEach(mail.flags::remove);
			}
			else {
				mail.flags.addAll(flags);
			}
			send(out, "* " + (box.mails.indexOf(mail) + 1) + " FETCH (FLAGS (" + String.join(" ", mail.flags) + "))");
		}
	}

	private static List<Mail> select(Box box, String set, boolean byUid) {
		TreeSet<Long> wanted = new TreeSet<>();
		long last = byUid ? box.nextUid - 1 : box.mails.size();
		for (String range : set.split(",")) {
			String[] ends = range.split(":");
			long from = ends[0].equals("*") ? last : Long.parseLong(ends[0]);
			long to = ends.length == 1 ? from : ends[1].equals("*") ? last : Long.parseLong(ends[1]);
			for (long i = from; i <= to; i++) {
				wanted.add(i);
			}
		}
		List<Mail> result = new ArrayList<>();
		for (int i = 0; i < box.mails.size(); i++) {
			if (wanted.contains(byUid ? box.mails.get(i).uid : i + 1L)) {
				result.add(box.mails.get(i));
			}
		}
		return result;
	}

	private static void search(OutputStream out, Box box, List<String> args, boolean byUid) throws Exception {
		if (args.getFirst().equalsIgnoreCase("CHARSET")) {
			args = args.subList(2, args.size());
		}
		StringBuilder found = new StringBuilder("* SEARCH");
		for (int i = 0; i < box.mails.size(); i++) {
			List<String> rest = new ArrayList<>(args);
			boolean matched = true;
			while (!rest.isEmpty()) {
				matched &= matches(box.mails.get(i), rest);
			}
			if (matched) {
				found.append(' ').append(byUid ? box.mails.get(i).uid : i + 1L);
			}
		}
		send(out, found.toString());
	}

	/** 조건 하나를 읽어서 판단하고, 읽은 만큼 rest에서 지운다. */
	private static boolean matches(Mail mail, List<String> rest) throws Exception {
		String key = rest.removeFirst().toUpperCase(Locale.ROOT);
		switch (key) {
			case "(" -> {
				boolean all = true;
				while (!rest.getFirst().equals(")")) {
					all &= matches(mail, rest);
				}
				rest.removeFirst();
				return all;
			}
			case "ALL" -> {
				return true;
			}
			case "NOT" -> {
				return !matches(mail, rest);
			}
			case "OR" -> {
				boolean a = matches(mail, rest);
				boolean b = matches(mail, rest);
				return a || b;
			}
			case "UNDELETED" -> {
				return !mail.flags.contains("\\Deleted");
			}
			case "DELETED" -> {
				return mail.flags.contains("\\Deleted");
			}
			case "SUBJECT" -> {
				return has(mail.parsed.getSubject(), rest.removeFirst());
			}
			case "FROM" -> {
				return has(unicode(mail.parsed.getFrom()), rest.removeFirst());
			}
			case "TO" -> {
				return has(unicode(mail.parsed.getRecipients(Message.RecipientType.TO)), rest.removeFirst());
			}
			case "BODY" -> {
				return has(MessageParser.parse(mail.parsed).text(), rest.removeFirst());
			}
			case "HEADER" -> {
				return has(mail.parsed.getHeader(rest.removeFirst(), " "), rest.removeFirst());
			}
			default -> throw new IllegalArgumentException("SEARCH " + key);
		}
	}

	private static String unicode(Address[] addresses) {
		StringBuilder s = new StringBuilder();
		for (Address a : addresses == null ? new Address[0] : addresses) {
			s.append(((InternetAddress) a).toUnicodeString()).append(' ');
		}
		return s.toString();
	}

	/** 명령은 ISO-8859-1로 읽었으므로 검색어를 UTF-8로 되돌린다. */
	private static boolean has(String value, String latin) {
		String wanted = new String(latin.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8);
		return value != null && value.toLowerCase(Locale.ROOT).contains(wanted.toLowerCase(Locale.ROOT));
	}

	private static void fetch(OutputStream out, Box box, List<String> args, boolean byUid) throws Exception {
		for (Mail mail : select(box, args.get(0), byUid)) {
			ByteArrayOutputStream line = new ByteArrayOutputStream();
			write(line, "* " + (box.mails.indexOf(mail) + 1) + " FETCH (UID " + mail.uid);
			for (String item : args.subList(1, args.size())) {
				String upper = item.toUpperCase(Locale.ROOT);
				switch (upper) {
					case "(", ")", "UID" -> {
					}
					case "FLAGS" -> write(line, " FLAGS (" + String.join(" ", mail.flags) + ")");
					case "INTERNALDATE" -> write(line, " INTERNALDATE \"27-Dec-2026 09:00:00 +0900\"");
					case "RFC822.SIZE" -> write(line, " RFC822.SIZE " + mail.raw.length);
					case "ENVELOPE" -> write(line, " ENVELOPE " + envelope(mail.parsed));
					case "BODYSTRUCTURE" -> write(line, " BODYSTRUCTURE " + structure(mail.parsed));
					default -> {
						if (!upper.startsWith("BODY[") && !upper.startsWith("BODY.PEEK[")) {
							throw new IllegalArgumentException("FETCH " + item);
						}
						String section = item.substring(item.indexOf('[') + 1, item.lastIndexOf(']'));
						String partial = item.substring(item.lastIndexOf(']') + 1);
						byte[] data = section(mail, section);
						String origin = "";
						if (!partial.isEmpty()) {
							String[] range = partial.substring(1, partial.length() - 1).split("\\.");
							int from = Math.min(Integer.parseInt(range[0]), data.length);
							data = java.util.Arrays.copyOfRange(data, from, (int) Math.min(data.length, (long) from + Integer.parseInt(range[1])));
							origin = "<" + range[0] + ">";
						}
						write(line, " BODY[" + section + "]" + origin + " {" + data.length + "}\r\n");
						line.write(data);
					}
				}
			}
			write(line, ")\r\n");
			out.write(line.toByteArray());
		}
		out.flush();
	}

	private static byte[] section(Mail mail, String section) throws Exception {
		String upper = section.toUpperCase(Locale.ROOT);
		if (section.isEmpty()) {
			return mail.raw;
		}
		if (upper.startsWith("HEADER.FIELDS")) {
			Set<String> names = Set.of(upper.substring(upper.indexOf('(') + 1, upper.indexOf(')')).split(" "));
			return headers(mail.parsed.getAllHeaders(), names);
		}
		if (upper.equals("HEADER")) {
			return headers(mail.parsed.getAllHeaders(), null);
		}
		if (upper.equals("TEXT")) {
			return mail.parsed.getRawInputStream().readAllBytes();
		}
		boolean mime = upper.endsWith(".MIME");
		MimePart part = mail.parsed;
		for (String number : (mime ? section.substring(0, section.length() - 5) : section).split("\\.")) {
			if (part.isMimeType("multipart/*")) {
				part = (MimePart) ((Multipart) part.getContent()).getBodyPart(Integer.parseInt(number) - 1);
			}
		}
		if (mime) {
			return headers(part.getAllHeaders(), null);
		}
		return part instanceof MimeMessage m ? m.getRawInputStream().readAllBytes()
				: ((jakarta.mail.internet.MimeBodyPart) part).getRawInputStream().readAllBytes();
	}

	private static byte[] headers(Enumeration<Header> headers, Set<String> names) {
		StringBuilder s = new StringBuilder();
		while (headers.hasMoreElements()) {
			Header h = headers.nextElement();
			if (names == null || names.contains(h.getName().toUpperCase(Locale.ROOT))) {
				s.append(h.getName()).append(": ").append(h.getValue()).append("\r\n");
			}
		}
		return s.append("\r\n").toString().getBytes(StandardCharsets.UTF_8);
	}

	private static String envelope(MimeMessage m) throws Exception {
		return "(" + string(m.getHeader("Date", null)) + " " + string(m.getHeader("Subject", null)) + " "
				+ addresses(m.getHeader("From", ",")) + " " + addresses(m.getHeader("From", ",")) + " "
				+ addresses(m.getHeader(m.getHeader("Reply-To") == null ? "From" : "Reply-To", ",")) + " "
				+ addresses(m.getHeader("To", ",")) + " " + addresses(m.getHeader("Cc", ",")) + " "
				+ addresses(m.getHeader("Bcc", ",")) + " " + string(m.getHeader("In-Reply-To", null)) + " "
				+ string(m.getMessageID()) + ")";
	}

	private static String addresses(String header) throws Exception {
		if (header == null) {
			return "NIL";
		}
		StringBuilder s = new StringBuilder("(");
		for (InternetAddress a : InternetAddress.parseHeader(header, false)) {
			String[] parts = a.getAddress().split("@", 2);
			String raw = a.toString();
			String name = raw.contains("<") ? raw.substring(0, raw.lastIndexOf('<')).strip().replaceAll("^\"|\"$", "") : null;
			s.append("(").append(string(name)).append(" NIL ").append(string(parts[0])).append(" ")
					.append(string(parts.length > 1 ? parts[1] : "")).append(")");
		}
		return s.append(")").toString();
	}

	private static String structure(MimePart part) throws Exception {
		ContentType type = new ContentType(part.getContentType());
		if (part.isMimeType("multipart/*")) {
			Multipart multipart = (Multipart) part.getContent();
			StringBuilder s = new StringBuilder("(");
			for (int i = 0; i < multipart.getCount(); i++) {
				s.append(structure((MimePart) multipart.getBodyPart(i)));
			}
			return s.append(" ").append(string(type.getSubType())).append(" ").append(parameters(type.getParameterList()))
					.append(" NIL NIL)").toString();
		}
		int size = Math.max(0, part.getSize());
		String disposition = "NIL";
		String header = part.getHeader("Content-Disposition", null);
		if (header != null) {
			ContentDisposition d = new ContentDisposition(header);
			disposition = "(" + string(d.getDisposition()) + " " + parameters(d.getParameterList()) + ")";
		}
		return "(" + string(type.getPrimaryType()) + " " + string(type.getSubType()) + " " + parameters(type.getParameterList())
				+ " " + string(part.getContentID()) + " NIL " + string(part.getEncoding() == null ? "7bit" : part.getEncoding()) + " "
				+ size + (type.getPrimaryType().equalsIgnoreCase("text") ? " 1" : "") + " NIL " + disposition + " NIL)";
	}

	private static String parameters(ParameterList list) {
		if (list == null || list.size() == 0) {
			return "NIL";
		}
		List<String> values = new ArrayList<>();
		for (String name : Collections.list(list.getNames())) {
			values.add(string(name) + " " + string(list.get(name)));
		}
		return "(" + String.join(" ", values) + ")";
	}

	private static String string(String s) {
		return s == null ? "NIL" : quote(s.replaceAll("\\r?\\n", ""));
	}

	private static String quote(String s) {
		return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
	}

	/** 한 명령을 단어로 나눈다. 괄호는 따로, BODY[...]<...>는 한 단어로 둔다. */
	private static List<String> readCommand(InputStream in, OutputStream out) throws IOException {
		List<String> tokens = new ArrayList<>();
		String line = readLine(in);
		while (line != null) {
			int literal = -1;
			int i = 0;
			while (i < line.length()) {
				char c = line.charAt(i);
				if (c == ' ') {
					i++;
				}
				else if (c == '(' || c == ')') {
					tokens.add(String.valueOf(c));
					i++;
				}
				else if (c == '"') {
					StringBuilder s = new StringBuilder();
					for (i++; line.charAt(i) != '"'; i++) {
						if (line.charAt(i) == '\\') {
							i++;
						}
						s.append(line.charAt(i));
					}
					tokens.add(s.toString());
					i++;
				}
				else if (c == '{' && line.endsWith("}")) {
					literal = Integer.parseInt(line.substring(i + 1, line.length() - 1).replace("+", ""));
					i = line.length();
				}
				else {
					int start = i;
					boolean bracket = false;
					while (i < line.length() && (bracket || " ()".indexOf(line.charAt(i)) < 0)) {
						bracket = line.charAt(i) == '[' || bracket && line.charAt(i) != ']';
						i++;
					}
					tokens.add(line.substring(start, i));
				}
			}
			if (literal < 0) {
				return tokens;
			}
			if (!line.endsWith("+}")) {
				send(out, "+ go");
			}
			tokens.add(new String(in.readNBytes(literal), StandardCharsets.ISO_8859_1));
			line = readLine(in);
		}
		return null;
	}

	private static String readLine(InputStream in) throws IOException {
		ByteArrayOutputStream line = new ByteArrayOutputStream();
		for (int b = in.read(); b != -1; b = in.read()) {
			if (b == '\n') {
				return line.toString(StandardCharsets.ISO_8859_1).replaceAll("\\r$", "");
			}
			line.write(b);
		}
		return null;
	}

	private static void send(OutputStream out, String line) throws IOException {
		out.write((line + "\r\n").getBytes(StandardCharsets.UTF_8));
		out.flush();
	}

	private static void write(ByteArrayOutputStream out, String s) throws IOException {
		out.write(s.getBytes(StandardCharsets.UTF_8));
	}

	/** 실제 계정 없이 화면을 볼 때 쓴다. 인수: IMAP 포트, SMTP 포트, 비밀번호(생략 가능) */
	public static void main(String[] args) throws Exception {
		FakeMailServer server = new FakeMailServer(Integer.parseInt(args[0]), Integer.parseInt(args[1]));
		if (args.length > 2) {
			server.password = args[2];
		}
		SampleMails.fill(server);
		System.out.println("fake mail server ready");
		Thread.currentThread().join();
	}
}
