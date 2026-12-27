package com.moneycomics.mail;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import com.moneycomics.mail.MailProperties.Account;
import com.moneycomics.mail.MailProperties.Server;

import jakarta.activation.DataHandler;
import jakarta.mail.Message.RecipientType;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import jakarta.mail.internet.MimeUtility;
import jakarta.mail.util.ByteArrayDataSource;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.HtmlUtils;

/** 메일을 만들어 SMTP 서버(기본 서버 또는 릴레이)로 보낸다. */
@Service
class MailSender {

	record Draft(String to, String cc, String bcc, String subject, String text, List<MultipartFile> files) {
	}

	private final MailProperties properties;

	MailSender(MailProperties properties) {
		this.properties = properties;
	}

	MimeMessage send(Account account, Draft draft, Mailbox.Thread thread) throws Exception {
		Session session = MailSessions.smtp(account);
		MimeMessage message = compose(session, account, draft, thread);
		Server server = account.smtp();
		try (Transport transport = session.getTransport("smtp")) {
			transport.connect(server.host(), server.port(), server.username(), server.password());
			transport.sendMessage(message, message.getAllRecipients());
		}
		return message;
	}

	MimeMessage compose(Session session, Account account, Draft draft, Mailbox.Thread thread) throws Exception {
		MimeMessage message = new DomainMessage(session, account.domain());
		message.setFrom(new InternetAddress(account.address(), account.name().isEmpty() ? null : account.name(), "UTF-8"));
		message.setRecipients(RecipientType.TO, addresses(draft.to()));
		message.setRecipients(RecipientType.CC, addresses(draft.cc()));
		message.setRecipients(RecipientType.BCC, addresses(draft.bcc()));
		int count = message.getAllRecipients() == null ? 0 : message.getAllRecipients().length;
		if (count == 0) {
			throw invalid("받는 사람을 입력해 주세요.");
		}
		if (count > properties.maxRecipients()) {
			throw invalid("한 번에 " + properties.maxRecipients() + "명까지 보낼 수 있습니다.");
		}
		message.setSubject(draft.subject().replaceAll("\\s+", " ").strip(), "UTF-8");
		message.setSentDate(new Date());
		if (thread != null && thread.messageId() != null) {
			String references = thread.references() == null ? "" : thread.references() + " ";
			message.setHeader("In-Reply-To", thread.messageId());
			message.setHeader("References", MimeUtility.fold(12, (references + thread.messageId()).replaceAll("\\s+", " ")));
		}

		// 글자만 있는 본문과 HTML 본문을 함께 넣는다. HTML만 있는 메일은 스팸 점수가 올라간다.
		MimeMultipart body = new MimeMultipart("alternative");
		MimeBodyPart plain = new MimeBodyPart();
		plain.setText(draft.text(), "UTF-8");
		MimeBodyPart html = new MimeBodyPart();
		html.setText(html(draft.text()), "UTF-8", "html");
		body.addBodyPart(plain);
		body.addBodyPart(html);

		if (draft.files().isEmpty()) {
			message.setContent(body);
		}
		else {
			MimeMultipart mixed = new MimeMultipart("mixed");
			MimeBodyPart wrapper = new MimeBodyPart();
			wrapper.setContent(body);
			mixed.addBodyPart(wrapper);
			for (MultipartFile file : draft.files()) {
				mixed.addBodyPart(attachment(file));
			}
			message.setContent(mixed);
		}
		message.saveChanges();
		return message;
	}

	private static MimeBodyPart attachment(MultipartFile file) throws Exception {
		String type = file.getContentType() == null ? "application/octet-stream" : file.getContentType();
		String name = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename().replaceAll("[\\p{Cntrl}\\\\/]", "_");
		MimeBodyPart part = new MimeBodyPart();
		part.setDataHandler(new DataHandler(new ByteArrayDataSource(file.getBytes(), type)));
		part.setDisposition(MimeBodyPart.ATTACHMENT);
		part.setFileName(MimeUtility.encodeText(name, "UTF-8", "B"));
		return part;
	}

	private static String html(String text) {
		return "<!DOCTYPE html><html lang=\"ko\"><head><meta charset=\"utf-8\"></head><body>"
				+ "<div style=\"font-family:'Apple SD Gothic Neo','Malgun Gothic',sans-serif;font-size:15px;line-height:1.7\">"
				+ HtmlUtils.htmlEscape(text, "UTF-8").replace("\r\n", "\n").replace("\n", "<br>\n") + "</div></body></html>";
	}

	private static InternetAddress[] addresses(String value) {
		List<InternetAddress> result = new ArrayList<>();
		try {
			for (InternetAddress address : InternetAddress.parse(value.replace(';', ',').replaceAll("[\\r\\n]", " "), true)) {
				address.validate();
				if (address.isGroup() || !address.getAddress().contains("@")) {
					throw new AddressException("not an address", address.getAddress());
				}
				if (address.getPersonal() != null) {
					address.setPersonal(address.getPersonal(), "UTF-8");
				}
				result.add(address);
			}
		}
		catch (AddressException | java.io.UnsupportedEncodingException e) {
			throw invalid("메일 주소를 확인해 주세요: " + value.strip());
		}
		return result.toArray(InternetAddress[]::new);
	}

	static ResponseStatusException invalid(String reason) {
		return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, reason);
	}

	/** Message-ID에 이 PC의 이름 대신 보내는 도메인을 쓴다. */
	private static final class DomainMessage extends MimeMessage {

		private final String domain;

		DomainMessage(Session session, String domain) {
			super(session);
			this.domain = domain;
		}

		@Override
		protected void updateMessageID() throws MessagingException {
			if (getMessageID() == null) {
				setHeader("Message-ID", "<" + UUID.randomUUID() + "@" + domain + ">");
			}
		}
	}
}
