package com.moneycomics.mail;

import java.io.IOException;
import java.util.Set;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** 같은 PC의 브라우저로 연 다른 웹사이트가 이 API를 부르지 못하게 막는다(CSRF, DNS 리바인딩). */
@Component
class LocalOnlyFilter extends OncePerRequestFilter {

	private static final Set<String> LOCAL = Set.of("localhost", "127.0.0.1");

	private static final Set<String> READ_ONLY = Set.of("GET", "HEAD");

	private final MailProperties properties;

	LocalOnlyFilter(MailProperties properties) {
		this.properties = properties;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		if (!allowed(request)) {
			response.sendError(HttpServletResponse.SC_FORBIDDEN);
			return;
		}
		response.setHeader("Cache-Control", "no-store");
		response.setHeader("X-Content-Type-Options", "nosniff");
		chain.doFilter(request, response);
	}

	private boolean allowed(HttpServletRequest request) {
		String forwarded = request.getHeader("X-Forwarded-Host");
		if (!LOCAL.contains(request.getServerName())
				|| forwarded != null && !properties.allowedHosts().contains(forwarded)
				|| "cross-site".equals(request.getHeader("Sec-Fetch-Site"))) {
			return false;
		}
		String origin = request.getHeader("Origin");
		if (origin == null) {
			return READ_ONLY.contains(request.getMethod());
		}
		return properties.allowedHosts().stream().anyMatch(host -> origin.equals("http://" + host));
	}
}
