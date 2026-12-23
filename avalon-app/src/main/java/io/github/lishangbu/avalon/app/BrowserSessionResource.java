package io.github.lishangbu.avalon.app;

import io.github.lishangbu.avalon.identity.api.model.AuthCredentials;
import io.github.lishangbu.avalon.identity.application.command.RegistrationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
class BrowserSessionResource {

	private final RegistrationService registrations;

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

}
