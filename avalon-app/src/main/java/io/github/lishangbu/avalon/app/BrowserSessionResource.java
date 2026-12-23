package io.github.lishangbu.avalon.app;

import io.github.lishangbu.avalon.identity.api.model.AuthCredentials;
import io.github.lishangbu.avalon.identity.application.command.RegistrationService;
import io.github.lishangbu.avalon.identity.application.model.DeviceView;
import io.github.lishangbu.avalon.platform.BusinessException;
import jakarta.servlet.http.HttpSession;
import java.security.Principal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
class BrowserSessionResource {

	static final String DEVICE_ID = "avalon.device-id";

	static final String DEVICE_LABEL = "avalon.device-label";

	private final RegistrationService registrations;

	private final FindByIndexNameSessionRepository<?> sessions;

	private final SessionRegistry sessionRegistry;

	@GetMapping("/csrf")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void csrf(CsrfToken token) {
		token.getToken();
	}

	@PostMapping("/register")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void register(@RequestBody AuthCredentials credentials) {
		registrations.register(credentials.username(), credentials.password());
	}

	@GetMapping("/session")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void current() {
	}

	@GetMapping("/sessions")
	List<DeviceView> devices(Principal principal, HttpSession current) {
		var activeIds = sessionRegistry.getAllSessions(principal.getName(), true)
			.stream()
			.map(org.springframework.security.core.session.SessionInformation::getSessionId)
			.collect(java.util.stream.Collectors.toSet());
		return sessions.findByPrincipalName(principal.getName())
			.values()
			.stream()
			.filter(session -> activeIds.contains(session.getId()) && session.getId().equals(current.getId()))
			.filter(session -> session.getAttribute(DEVICE_ID) != null)
			.map(session -> new DeviceView(session.getAttribute(DEVICE_ID), session.getAttribute(DEVICE_LABEL),
					session.getId().equals(current.getId())))
			.toList();
	}

	@DeleteMapping("/sessions/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void revoke(@PathVariable("id") String id, Principal principal, HttpSession current) {
		var target = sessions.findByPrincipalName(principal.getName())
			.values()
			.stream()
			.filter(session -> id.equals(session.getAttribute(DEVICE_ID)))
			.findFirst()
			.orElseThrow(() -> new BusinessException(404, "设备会话不存在"));
		if (target.getId().equals(current.getId()))
			current.invalidate();
		else
			sessions.deleteById(target.getId());
	}

}
