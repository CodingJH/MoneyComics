package com.moneycomics.mail;

import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import jakarta.mail.Address;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.internet.ContentType;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimePart;
import jakarta.mail.internet.MimeUtility;

/** 메일 한 통을 본문과 첨부파일로 나눈다. */
final class MessageParser {

	record Person(String name, String address) {
	}

	record Attachment(int index, String name, String type, int size, String contentId) {
	}

	record Body(String text, String html, List<Attachment> attachments) {
	}

	private static final int MAX_DEPTH = 20;

	private static final int MAX_BODY_BYTES = 5 * 1024 * 1024;

	private MessageParser() {
	}

	static Body parse(Part message) throws MessagingException, IOException {
		StringBuilder text = new StringBuilder();
		StringBuilder html = new StringBuilder();
		List<Attachment> attachments = new ArrayList<>();
		List<Part> leaves = leaves(message);
		for (int i = 0; i < leaves.size(); i++) {
			Part part = leaves.get(i);
			if (isBody(part)) {
				StringBuilder target = part.isMimeType("text/html") ? html : text;
				target.append(target.isEmpty() ? "" : "\n").append(decode(part));
			}
			else {
				attachments.add(new Attachment(i, fileName(part, i), type(part), part.getSize(), contentId(part)));
			}
		}
		return new Body(text.toString(), html.toString(), attachments);
	}

	/** 첨부파일 번호는 이 목록에서의 위치다. */
	static List<Part> leaves(Part message) throws MessagingException, IOException {
		List<Part> leaves = new ArrayList<>();
		collect(message, 0, leaves);
		return leaves;
	}

	private static void collect(Part part, int depth, List<Part> leaves) throws MessagingException, IOException {
		if (depth < MAX_DEPTH && part.isMimeType("multipart/*") && part.getContent() instanceof Multipart multipart) {
			for (int i = 0; i < multipart.getCount(); i++) {
				collect(multipart.getBodyPart(i), depth + 1, leaves);
			}
		}
		else {
			leaves.add(part);
		}
	}

	private static boolean isBody(Part part) throws MessagingException {
		return (part.isMimeType("text/plain") || part.isMimeType("text/html"))
				&& !Part.ATTACHMENT.equalsIgnoreCase(part.getDisposition()) && part.getFileName() == null;
	}

	private static String decode(Part part) throws MessagingException, IOException {
		try (InputStream in = part.getInputStream()) {
			return new String(in.readNBytes(MAX_BODY_BYTES), charset(part));
		}
	}

	/** 국내 메일은 EUC-KR이라고 적고 실제로는 확장 완성형(MS949) 글자를 쓰는 일이 많다. */
	private static Charset charset(Part part) {
		try {
			String name = new ContentType(part.getContentType()).getParameter("charset");
			if (name == null) {
				return StandardCharsets.UTF_8;
			}
			String lower = name.strip().toLowerCase(Locale.ROOT);
			if (lower.startsWith("ks_c_5601") || lower.equals("euc-kr") || lower.equals("cp949")) {
				return Charset.forName("x-windows-949");
			}
			return Charset.forName(MimeUtility.javaCharset(lower));
		}
		catch (MessagingException | IllegalArgumentException e) {
			return StandardCharsets.UTF_8;
		}
	}

	static String type(Part part) throws MessagingException {
		return part.getContentType().split(";", 2)[0].strip().toLowerCase(Locale.ROOT);
	}

	static String fileName(Part part, int index) throws MessagingException {
		String name = part.getFileName();
		if (name == null || name.isBlank()) {
			return "첨부파일-" + (index + 1) + (part.isMimeType("message/rfc822") ? ".eml" : "");
		}
		try {
			name = MimeUtility.decodeText(name);
		}
		catch (UnsupportedEncodingException e) {
			// 풀 수 없는 이름은 받은 그대로 보여 준다.
		}
		return name.replaceAll("[\\p{Cntrl}\\\\/:*?\"<>|]", "_");
	}

	private static String contentId(Part part) throws MessagingException {
		String id = part instanceof MimePart mime ? mime.getContentID() : null;
		return id == null ? null : id.strip().replaceAll("^<|>$", "");
	}

	static List<Person> people(Address[] addresses) {
		if (addresses == null) {
			return List.of();
		}
		return Arrays.stream(addresses).map(a -> a instanceof InternetAddress i
				? new Person(i.getPersonal() == null ? "" : i.getPersonal(), i.getAddress() == null ? "" : i.getAddress())
				: new Person("", a.toString())).toList();
	}
}
