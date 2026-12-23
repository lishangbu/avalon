package io.github.lishangbu.avalon.app;

import io.github.lishangbu.avalon.content.text.ForbiddenWordsCatalog;
import io.github.lishangbu.avalon.identity.application.command.RegistrationService;
import io.github.lishangbu.avalon.platform.BusinessException;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.springframework.context.annotation.*;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.session.ConcurrentSessionFilter;
import org.springframework.security.web.session.SessionInformationExpiredStrategy;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.authentication.session.SessionAuthenticationException;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;
import org.springframework.session.security.SpringSessionBackedSessionRegistry;

/** 浏览器通过同源 Cookie 发送会话 ID，Spring Security 校验写请求的 CSRF 令牌。 */
@Configuration
public class SecurityConfiguration {

	@Bean
	SecurityFilterChain security(HttpSecurity http, AuthenticationManager authentication,
			SessionRegistry sessionRegistry, ForbiddenWordsCatalog forbiddenWords) throws Exception {
		return http.authenticationManager(authentication)
			.csrf(csrf -> csrf.spa())
			.requestCache(cache -> cache.disable())
			.sessionManagement(session -> session.maximumSessions(1)
				.maxSessionsPreventsLogin(false)
				.sessionRegistry(sessionRegistry))
			.formLogin(form -> form.loginPage("/login")
				.loginProcessingUrl("/api/auth/login")
				.authenticationDetailsSource(request -> {
					try {
						RegistrationService.validate(request.getParameter("username"),
								request.getParameter("password"));
					}
					catch (BusinessException failure) {
						throw new InvalidLogin(failure.getMessage());
					}
					String label = request.getParameter("device");
					if (forbiddenWords.contains(label))
						throw new InvalidLogin("设备名称包含不允许使用的内容，请修改后重试");
					return label == null || label.isBlank() ? "浏览器" : label.substring(0, Math.min(label.length(), 80));
				})
				.successHandler((request, response, result) -> {
					var session = request.getSession();
					session.setAttribute(BrowserSessionResource.DEVICE_ID, UUID.randomUUID().toString());
					session.setAttribute(BrowserSessionResource.DEVICE_LABEL, result.getDetails());
					response.setStatus(204);
				})
				.failureHandler((request, response, failure) -> {
					if (failure instanceof SessionAuthenticationException)
						writeError(response, 409, "登录设备已达上限，请先退出其他设备");
					else if (failure instanceof InvalidLogin)
						writeError(response, 400, failure.getMessage());
					else
						writeError(response, 401, "账号或密码不正确");
				}))
			.logout(logout -> logout.logoutUrl("/api/auth/logout")
				.logoutSuccessHandler((request, response, result) -> response.setStatus(204)))
			.exceptionHandling(errors -> errors
				.authenticationEntryPoint((request, response, failure) -> writeError(response, 401, "请先登录"))
				.accessDeniedHandler((request, response, failure) -> writeError(response, 403, "请求验证失败，请重试")))
			.authorizeHttpRequests(auth -> auth
				.dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.FORWARD, DispatcherType.ASYNC)
				.permitAll()
				.requestMatchers("/api/auth/csrf", "/api/auth/register", "/api/auth/login", "/actuator/health",
						"/actuator/health/**")
				.permitAll()
				.requestMatchers("/api/**")
				.authenticated()
				.anyRequest()
				.permitAll())
			.headers(headers -> headers
				.referrerPolicy(policy -> policy.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
				.contentSecurityPolicy(policy -> policy.policyDirectives(
						"default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; font-src 'self' data:; connect-src 'self'; object-src 'none'; base-uri 'self'; frame-ancestors 'none'")))
			.addFilterAfter(
					new ConcurrentSessionFilter(sessionRegistry,
							expired -> writeError(expired.getResponse(), 401, "会话已失效，请重新登录")),
					SecurityContextHolderFilter.class)
			.build();
	}

	@Bean
	SessionRegistry sessionRegistry(JdbcIndexedSessionRepository sessions) {
		return new SpringSessionBackedSessionRegistry<>(sessions);
	}

	private static void writeError(HttpServletResponse response, int status, String message) throws IOException {
		response.setStatus(status);
		response.setContentType("application/json;charset=UTF-8");
		response.getWriter().write("{\"message\":\"" + message + "\"}");
	}

	private static class InvalidLogin extends AuthenticationException {

		InvalidLogin(String message) {
			super(message);
		}

	}

}
