package com.moneycomics.mail;

import java.nio.charset.StandardCharsets;
import java.util.List;

import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.RequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 가짜 메일 서버에 실제로 IMAP과 SMTP로 접속해 전체 흐름을 확인한다. */
@SpringBootTest
@AutoConfigureMockMvc
class MailApiTests {

	private static final String ORIGIN = "http://localhost:3001";

	private static FakeMailServer server;

	@Autowired
	MockMvc mvc;

	@DynamicPropertySource
	static void account(DynamicPropertyRegistry registry) throws Exception {
		server = new FakeMailServer(0, 0);
		registry.add("mail.accounts[0].address", () -> "contact@moneycomics.com");
		registry.add("mail.accounts[0].name", () -> "머니코믹스");
		registry.add("mail.accounts[0].password", () -> FakeMailServer.PASSWORD);
		registry.add("mail.accounts[0].imap.host", () -> "127.0.0.1");
		registry.add("mail.accounts[0].imap.port", server::imapPort);
		registry.add("mail.accounts[0].smtp.host", () -> "127.0.0.1");
		registry.add("mail.accounts[0].smtp.port", server::smtpPort);
		registry.add("mail.accounts[1].address", () -> "wrong@moneycomics.com");
		registry.add("mail.accounts[1].password", () -> "wrong");
		registry.add("mail.accounts[1].imap.host", () -> "127.0.0.1");
		registry.add("mail.accounts[1].imap.port", server::imapPort);
		registry.add("mail.accounts[1].smtp.host", () -> "127.0.0.1");
		registry.add("mail.accounts[1].smtp.port", server::smtpPort);
	}

	@AfterAll
	static void stop() throws Exception {
		server.close();
	}

	@BeforeEach
	void refill() {
		server.capabilities = "IMAP4rev1 MOVE UIDPLUS IDLE";
		server.deliveries.clear();
		server.boxes.values().forEach(box -> {
			box.mails.clear();
			box.nextUid = 1;
		});
		SampleMails.fill(server);
	}

	@Test
	void foldersHaveKoreanNamesAndUnreadCounts() throws Exception {
		mvc.perform(get("/api/accounts/0/folders")).andExpect(status().isOk())
				.andExpect(jsonPath("$[*].label", contains("받은편지함", "보낸편지함", "임시보관함", "스팸함", "휴지통")))
				.andExpect(jsonPath("$[0].unread").value(3));
	}

	@Test
	void messagesAreNewestFirstAndPaged() throws Exception {
		list("").andExpect(jsonPath("$.total").value(38)).andExpect(jsonPath("$.items", hasSize(30)))
				.andExpect(jsonPath("$.items[0].subject").value("계약서 보내드립니다"))
				.andExpect(jsonPath("$.items[0].from[0].name").value("이영희"))
				.andExpect(jsonPath("$.items[0].attached").value(true))
				.andExpect(jsonPath("$.items[1].attached").value(false));
		mvc.perform(get("/api/accounts/0/messages").param("page", "2")).andExpect(jsonPath("$.items", hasSize(8)))
				.andExpect(jsonPath("$.items[7].subject").value("Weekly update 1"));
		mvc.perform(get("/api/accounts/0/messages").param("page", "9")).andExpect(jsonPath("$.items", hasSize(0)));
	}

	@Test
	void unknownFolderIsNotFound() throws Exception {
		mvc.perform(get("/api/accounts/0/messages").param("folder", "Nowhere")).andExpect(status().isNotFound());
		list("").andExpect(jsonPath("$.total").value(38));
	}

	@Test
	void searchFindsKoreanInSubjectSenderAndBody() throws Exception {
		list("계약서").andExpect(jsonPath("$.total").value(1));
		list("김철수").andExpect(jsonPath("$.items[0].uid").value(36));
		list("협업을 제안").andExpect(jsonPath("$.items[0].uid").value(37));
	}

	@Test
	void readsLegacyKoreanWithoutMarkingItRead() throws Exception {
		mvc.perform(get("/api/accounts/0/messages/36").param("folder", "INBOX")).andExpect(status().isOk())
				.andExpect(jsonPath("$.text", containsString("뷁 글자도 보입니다.")))
				.andExpect(jsonPath("$.summary.seen").value(false));
		assertThat(server.boxes.get("INBOX").mails.get(35).flags).isEmpty();
	}

	@Test
	void preloadsSmallMessagesWithoutMarkingThemRead() throws Exception {
		server.receive("From: big@example.com\r\nSubject: big\r\nMessage-ID: <big@example.com>\r\n\r\n" + "0123456789\r\n".repeat(12_000));
		list("");
		int before = server.commands;
		mvc.perform(get("/api/accounts/0/messages/small").param("folder", "INBOX").param("uids", "36", "37", "38", "39", "999"))
				.andExpect(status().isOk()).andExpect(jsonPath("$[*].summary.uid", contains(36, 37, 38)))
				.andExpect(jsonPath("$[0].text", containsString("뷁 글자도 보입니다.")))
				.andExpect(jsonPath("$[1].attachments[0].contentId").value("logo@x"))
				.andExpect(jsonPath("$[2].attachments[0].name").value("계약서.pdf"));
		assertThat(server.commands - before).isLessThanOrEqualTo(5);
		assertThat(server.boxes.get("INBOX").mails).filteredOn(m -> m.uid >= 36).allMatch(m -> m.flags.isEmpty());

		mvc.perform(get("/api/accounts/0/messages/39").param("folder", "INBOX")).andExpect(status().isOk())
				.andExpect(jsonPath("$.text", containsString("0123456789")));
		mvc.perform(get("/api/accounts/0/messages/small").param("folder", "INBOX").param("uids", "1,2,3,4,5,6,7,8,9,10,11"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void readsHtmlWithInlineImage() throws Exception {
		mvc.perform(get("/api/accounts/0/messages/37").param("folder", "INBOX"))
				.andExpect(jsonPath("$.html", containsString("광고 협업 제안")))
				.andExpect(jsonPath("$.attachments[0].contentId").value("logo@x"));
		mvc.perform(get("/api/accounts/0/messages/37/attachments/2").param("folder", "INBOX"))
				.andExpect(content().contentType(MediaType.IMAGE_PNG));
	}

	@Test
	void downloadsAttachmentWithKoreanName() throws Exception {
		mvc.perform(get("/api/accounts/0/messages/38").param("folder", "INBOX"))
				.andExpect(jsonPath("$.attachments[0].name").value("계약서.pdf"))
				.andExpect(jsonPath("$.attachments[0].index").value(1));
		mvc.perform(get("/api/accounts/0/messages/38/attachments/1").param("folder", "INBOX"))
				.andExpect(content().contentType(MediaType.APPLICATION_OCTET_STREAM))
				.andExpect(header().string("Content-Disposition", containsString("attachment")))
				.andExpect(content().string("%PDF-test"));
		mvc.perform(get("/api/accounts/0/messages/38/attachments/9").param("folder", "INBOX")).andExpect(status().isNotFound());
	}

	@Test
	void marksMovesAndDeletes() throws Exception {
		act("seen?value=true", "INBOX", 38).andExpect(status().isOk());
		assertThat(server.boxes.get("INBOX").mails.getLast().flags).contains("\\Seen");
		act("delete", "INBOX", 38).andExpect(status().isConflict());
		act("move?to=TRASH", "INBOX", 38).andExpect(status().isOk());
		assertThat(server.boxes.get("INBOX").mails).hasSize(37);
		assertThat(server.boxes.get("Trash").mails).hasSize(1);
		act("delete", "Trash", 1).andExpect(status().isOk());
		assertThat(server.boxes.get("Trash").mails).isEmpty();
		act("move?to=SENT", "INBOX", 37).andExpect(status().isBadRequest());
	}

	@Test
	void serverWithoutMoveKeepsOthersDeletedMail() throws Exception {
		server.capabilities = "IMAP4rev1";
		server.dropConnections();
		server.boxes.get("INBOX").mails.getFirst().flags.add("\\Deleted");
		act("move?to=TRASH", "INBOX", 38).andExpect(status().isOk());
		assertThat(server.boxes.get("Trash").mails).hasSize(1);
		assertThat(server.boxes.get("INBOX").mails).hasSize(38);
		list("").andExpect(jsonPath("$.total").value(36));
		server.capabilities = "IMAP4rev1 MOVE UIDPLUS IDLE";
		server.dropConnections();
	}

	@Test
	void reconnectsAfterTheServerDropsTheConnection() throws Exception {
		list("").andExpect(status().isOk());
		int before = server.logins;
		list("").andExpect(status().isOk());
		assertThat(server.logins).isEqualTo(before);
		server.dropConnections();
		list("").andExpect(status().isOk());
		assertThat(server.logins).isEqualTo(before + 1);
	}

	@Test
	void sendsReplyWithAttachment() throws Exception {
		mvc.perform(multipart("/api/accounts/0/send")
				.file(new MockMultipartFile("files", "견적서 최종.pdf", "application/pdf", "PDF".getBytes()))
				.param("to", "\"김, 철수\" <kim@example.co.kr>; lee@example.com").param("bcc", "hidden@example.com")
				.param("subject", "Re: 광고 협업\r\nX-Injected: 1").param("text", "안녕하세요.\n<b>감사합니다</b>")
				.param("replyFolder", "INBOX").param("replyUid", "37").header("Origin", ORIGIN))
				.andExpect(status().isOk());

		FakeMailServer.Delivery delivery = server.deliveries.getFirst();
		assertThat(delivery.to()).containsExactly("kim@example.co.kr", "lee@example.com", "hidden@example.com");
		assertThat(new String(delivery.raw(), StandardCharsets.UTF_8)).doesNotContain("hidden@example.com")
				.isASCII();
		MimeMessage sent = FakeMailServer.parse(delivery.raw());
		assertThat(sent.getSubject()).isEqualTo("Re: 광고 협업 X-Injected: 1");
		assertThat(sent.getHeader("X-Injected")).isNull();
		assertThat(MessageParser.people(sent.getFrom()))
				.containsExactly(new MessageParser.Person("머니코믹스", "contact@moneycomics.com"));
		assertThat(sent.getMessageID()).endsWith("@moneycomics.com>");
		assertThat(sent.getHeader("In-Reply-To", null)).isEqualTo("<html@example.com>");
		assertThat(sent.getHeader("References", null)).contains("<first@example.com>", "<html@example.com>");
		MessageParser.Body body = MessageParser.parse(sent);
		assertThat(body.text()).contains("<b>감사합니다</b>");
		assertThat(body.html()).contains("&lt;b&gt;감사합니다&lt;/b&gt;");
		assertThat(body.attachments()).extracting(MessageParser.Attachment::name).containsExactly("견적서 최종.pdf");

		// 저장과 답장 표시는 뒤에서 한다.
		for (int i = 0; i < 500 && !server.boxes.get("INBOX").mails.get(36).flags.contains("\\Answered"); i++) {
			Thread.sleep(10);
		}
		assertThat(server.boxes.get("Sent").mails).hasSize(1);
		assertThat(server.boxes.get("Sent").mails.getFirst().flags).contains("\\Seen");
		assertThat(server.boxes.get("INBOX").mails.get(36).flags).contains("\\Answered");
	}

	@Test
	void rejectsBadRecipients() throws Exception {
		for (String to : List.of("", "not-an-address", "a@b.com, ,x y@z")) {
			send(to).andExpect(status().isUnprocessableContent());
		}
		send("a@example.com,".repeat(51)).andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.detail", containsString("50명")));
		send("nobody@example.com").andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.detail", containsString("no such user")));
		assertThat(server.deliveries).isEmpty();
		assertThat(server.boxes.get("Sent").mails).isEmpty();
	}

	@Test
	void explainsLoginFailure() throws Exception {
		mvc.perform(get("/api/accounts/1/folders")).andExpect(status().isBadGateway())
				.andExpect(jsonPath("$.detail", containsString("로그인"))).andExpect(jsonPath("$.login.failures").value(1))
				.andExpect(jsonPath("$.login.maxFailures").value(3)).andExpect(jsonPath("$.login.locked").value(false))
				.andExpect(jsonPath("$.login.retryAfterSeconds").value(0));
		int before = server.logins;
		for (RequestBuilder request : List.<RequestBuilder>of(get("/api/accounts/1/messages"),
				post("/api/accounts/1/login").header("Origin", ORIGIN),
				multipart("/api/accounts/1/send").param("to", "a@example.com").header("Origin", ORIGIN))) {
			mvc.perform(request).andExpect(status().isBadGateway()).andExpect(jsonPath("$.login.failures").value(1));
		}
		assertThat(server.logins).isEqualTo(before);
		mvc.perform(get("/api/accounts/7/folders")).andExpect(status().isNotFound());
	}

	@Test
	void blocksOtherSites() throws Exception {
		mvc.perform(get("/api/accounts").header("Host", "evil.example").with(r -> {
			r.setServerName("evil.example");
			return r;
		})).andExpect(status().isForbidden());
		mvc.perform(get("/api/accounts").header("X-Forwarded-Host", "evil.example:3001")).andExpect(status().isForbidden());
		mvc.perform(get("/api/accounts").header("Sec-Fetch-Site", "cross-site")).andExpect(status().isForbidden());
		for (RequestBuilder request : List.<RequestBuilder>of(multipart("/api/accounts/0/send").param("to", "a@example.com"),
				multipart("/api/accounts/0/send").param("to", "a@example.com").header("Origin", "http://evil.example"))) {
			mvc.perform(request).andExpect(status().isForbidden());
		}
		assertThat(server.deliveries).isEmpty();
	}

	private ResultActions list(String q) throws Exception {
		return mvc.perform(get("/api/accounts/0/messages").param("q", q)).andExpect(status().isOk());
	}

	private ResultActions act(String action, String folder, long uid) throws Exception {
		return mvc.perform(post("/api/accounts/0/messages/" + action).header("Origin", ORIGIN)
				.contentType(MediaType.APPLICATION_JSON).content("{\"folder\":\"" + folder + "\",\"uids\":[" + uid + "]}"));
	}

	private ResultActions send(String to) throws Exception {
		return mvc.perform(multipart("/api/accounts/0/send").param("to", to).param("text", "본문").header("Origin", ORIGIN));
	}
}
