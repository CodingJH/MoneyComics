package com.moneycomics.mail;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import jakarta.mail.MessagingException;
import org.eclipse.angus.mail.imap.IMAPFolder;

record MailFolder(String id, String label, Role role, int unread) {

	enum Role {

		INBOX("받은편지함", "", "inbox"),
		SENT("보낸편지함", "\\Sent", "sent", "sent messages", "sent items", "보낸메일함", "보낸편지함"),
		DRAFTS("임시보관함", "\\Drafts", "drafts", "임시보관함"),
		JUNK("스팸함", "\\Junk", "junk", "spam", "bulk mail", "스팸메일함", "스팸함", "스팸편지함"),
		TRASH("휴지통", "\\Trash", "trash", "deleted messages", "deleted items", "휴지통"),
		OTHER("", "");

		final String label;

		final String attribute;

		private final List<String> names;

		Role(String label, String attribute, String... names) {
			this.label = label;
			this.attribute = attribute;
			this.names = List.of(names);
		}

		/** 서버가 알려 준 용도(RFC 6154)를 먼저 믿고, 없으면 폴더 이름으로 짐작한다. */
		static Role of(IMAPFolder folder) throws MessagingException {
			if (folder.getFullName().equalsIgnoreCase("INBOX")) {
				return INBOX;
			}
			List<String> attributes = Arrays.asList(folder.getAttributes());
			for (Role role : values()) {
				if (!role.attribute.isEmpty() && attributes.stream().anyMatch(role.attribute::equalsIgnoreCase)) {
					return role;
				}
			}
			String name = folder.getName().toLowerCase(Locale.ROOT);
			return Arrays.stream(values()).filter(r -> r.names.contains(name)).findFirst().orElse(OTHER);
		}
	}
}
