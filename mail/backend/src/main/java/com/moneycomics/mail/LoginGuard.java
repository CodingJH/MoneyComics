package com.moneycomics.mail;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;

import jakarta.mail.AuthenticationFailedException;

/**
 * 계정 하나의 로그인 실패를 기억해, 틀린 로그인을 메일 서버에 계속 보내지 않게 한다.
 * 자동 시도는 1분 간격으로 3번까지만 하고, 그 뒤에는 사용자가 "다시 시도"를 눌러야 한다. 이것도 1분에 한 번이다.
 */
class LoginGuard {

	static final int MAX_FAILURES = 3;

	static final Duration RETRY_INTERVAL = Duration.ofMinutes(1);

	/** 화면이 1분마다 확인하므로, 시계가 조금 어긋나도 그 차례를 건너뛰지 않게 약간 짧게 잡는다. */
	static final Duration AUTO_INTERVAL = Duration.ofSeconds(55);

	/** locked면 자동 시도를 멈춘 것이다. retryAfterSeconds가 지나야 "다시 시도"를 누를 수 있다. */
	record State(int failures, int maxFailures, boolean locked, long retryAfterSeconds) {
	}

	/** attempted가 false면 메일 서버에 접속하지 않고 막은 것이다. */
	static final class LoginFailedException extends AuthenticationFailedException {

		final transient State state;

		final boolean attempted;

		LoginFailedException(String message, State state, boolean attempted) {
			super(message);
			this.state = state;
			this.attempted = attempted;
		}
	}

	private final InstantSource clock;

	private int failures;

	private Instant lastAttempt = Instant.MIN;

	private Instant retryAt = Instant.MIN;

	LoginGuard(InstantSource clock) {
		this.clock = clock;
	}

	/** 자동으로 로그인해도 되는지 확인한다. */
	void beforeLogin() throws LoginFailedException {
		if (failures >= MAX_FAILURES || failures > 0 && clock.instant().isBefore(lastAttempt.plus(AUTO_INTERVAL))) {
			throw blocked();
		}
		lastAttempt = clock.instant();
	}

	/** 사용자가 "다시 시도"를 눌렀을 때 확인한다. */
	void beforeRetry() throws LoginFailedException {
		if (failures < MAX_FAILURES) {
			beforeLogin();
			return;
		}
		if (clock.instant().isBefore(retryAt)) {
			throw blocked();
		}
		lastAttempt = clock.instant();
		retryAt = lastAttempt.plus(RETRY_INTERVAL);
	}

	void succeeded() {
		failures = 0;
		retryAt = Instant.MIN;
	}

	LoginFailedException failed(AuthenticationFailedException e) {
		failures = Math.min(MAX_FAILURES, failures + 1);
		return new LoginFailedException(e.getMessage(), state(), true);
	}

	void requireNoFailure() throws LoginFailedException {
		if (failures > 0) {
			throw blocked();
		}
	}

	private LoginFailedException blocked() {
		return new LoginFailedException("login blocked", state(), false);
	}

	private State state() {
		Instant now = clock.instant();
		long wait = now.isBefore(retryAt) ? Duration.between(now, retryAt).plusMillis(999).toSeconds() : 0;
		return new State(failures, MAX_FAILURES, failures >= MAX_FAILURES, wait);
	}
}
