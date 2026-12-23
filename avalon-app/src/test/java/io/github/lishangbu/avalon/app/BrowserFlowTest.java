package io.github.lishangbu.avalon.app;

import io.github.lishangbu.avalon.character.application.command.CharacterCommandService;
import io.github.lishangbu.avalon.character.application.query.CharacterQueryService;
import io.github.lishangbu.avalon.identity.application.query.AccountQueryService;
import java.util.*;
import java.util.Map;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 真实 PostgreSQL 集成测试：身份隔离、轮换撤销、相邻移动、幂等和事务均经过 HTTP/数据库。
 */
class BrowserFlowTest extends SpringIntegrationTest {

	@Autowired
	CharacterCommandService characters;

	@Autowired
	CharacterQueryService characterQueries;

	@Autowired
	AccountQueryService accountQueries;

	private String unique() {
		return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
	}

	private Map<String, String> credentials() {
		return Map.of("username", "u_" + unique(), "password", "Test-password-123", "device", "晨露浏览器");
	}

	private String register(Map<String, String> credentials) {
		return registerAndLogin(credentials.get("username"), credentials.get("password"), credentials.get("device"));
	}

	/**
	 * 验证密码认证后的创角、移动和归属隔离。非法职业、旧revision和非相邻移动必须被拒绝；接口返回值只来自认证账号，不接受外部角色指定。
	 */
	@Test
	void loginCharacterMapAndOwnership() {
		client.get().uri("/api/world").exchange().expectStatus().isEqualTo(401);
		var credentials = credentials();
		String tokens = register(credentials);
		assertEquals(401, loginResponse(credentials.get("username"), "incorrect-password", "浏览器").getStatus().value());
		client.get()
			.uri("/api/world")
			.headers(headers -> sessionHeaders(headers, tokens))
			.exchange()
			.expectStatus()
			.isEqualTo(200)
			.expectBody()
			.jsonPath("$.character")
			.isEqualTo(null);
		String name = "旅人" + unique();
		Map<String, String> request = Map.of("name", name, "profession", "WARRIOR");
		String id = jsonMapper
			.readTree(client.post()
				.uri("/api/world/character")
				.headers(headers -> sessionHeaders(headers, tokens))
				.contentType(MediaType.APPLICATION_JSON)
				.body(request)
				.exchange()
				.expectStatus()
				.isEqualTo(200)
				.expectBody()
				.jsonPath("$.location")
				.isEqualTo("VILLAGE_HOME")
				.returnResult()
				.getResponseBody())
			.at("/id")
			.asString();
		assertTrue(id.matches("[0-9]+"));
		client.post()
			.uri("/api/world/character")
			.headers(headers -> sessionHeaders(headers, tokens))
			.contentType(MediaType.APPLICATION_JSON)
			.body(request)
			.exchange()
			.expectStatus()
			.isEqualTo(200)
			.expectBody()
			.jsonPath("$.id")
			.isEqualTo(id);
		client.post()
			.uri("/api/world/character")
			.headers(headers -> sessionHeaders(headers, tokens))
			.contentType(MediaType.APPLICATION_JSON)
			.body(Map.of("name", name, "profession", "MAGE"))
			.exchange()
			.expectStatus()
			.isEqualTo(409);
		client.post()
			.uri("/api/world/move")
			.headers(headers -> sessionHeaders(headers, tokens))
			.contentType(MediaType.APPLICATION_JSON)
			.body(Map.of("destination", "SQUARE", "expectedRevision", 0))
			.exchange()
			.expectStatus()
			.isEqualTo(400);
		Map<String, Object> move = Map.of("destination", "STONE_PATH", "expectedRevision", 0);
		for (int i = 0; i < 2; i++)
			client.post()
				.uri("/api/world/move")
				.headers(headers -> sessionHeaders(headers, tokens))
				.contentType(MediaType.APPLICATION_JSON)
				.body(move)
				.exchange()
				.expectStatus()
				.isEqualTo(200)
				.expectBody()
				.jsonPath("$.revision")
				.isEqualTo(1);
		client.post()
			.uri("/api/world/move")
			.headers(headers -> sessionHeaders(headers, tokens))
			.contentType(MediaType.APPLICATION_JSON)
			.body(Map.of("destination", "SQUARE", "expectedRevision", 0))
			.exchange()
			.expectStatus()
			.isEqualTo(409);
		String stranger = register(credentials());
		client.get()
			.uri("/api/world")
			.headers(headers -> sessionHeaders(headers, stranger))
			.exchange()
			.expectStatus()
			.isEqualTo(200)
			.expectBody()
			.jsonPath("$.character")
			.isEqualTo(null);
		client.post()
			.uri("/api/world/move")
			.headers(headers -> sessionHeaders(headers, stranger))
			.contentType(MediaType.APPLICATION_JSON)
			.body(move)
			.exchange()
			.expectStatus()
			.isEqualTo(404);
	}

	@Test
	void limitsSessionsAndRevokesOnlyOwnedDevices() {
		var credentials = credentials();
		String first = register(credentials);
		String second = login(credentials.get("username"), credentials.get("password"), "第二台");
		var devices = client.get()
			.uri("/api/auth/sessions")
			.headers(headers -> sessionHeaders(headers, second))
			.exchange()
			.expectStatus()
			.isEqualTo(200)
			.expectBody(JsonNode.class)
			.returnResult()
			.getResponseBody();
		assertEquals(1, devices.size());
		String stranger = register(credentials());
		client.get()
			.uri("/api/auth/session")
			.headers(headers -> sessionHeaders(headers, first))
			.exchange()
			.expectStatus()
			.isEqualTo(401);
		client.delete()
			.uri("/api/auth/sessions/unknown")
			.headers(headers -> sessionHeaders(headers, stranger))
			.exchange()
			.expectStatus()
			.isEqualTo(404);
		client.get()
			.uri("/api/auth/session")
			.headers(headers -> sessionHeaders(headers, second))
			.exchange()
			.expectStatus()
			.isNoContent();
	}

	@Test
	void concurrentRegistrationReturnsConflictWithoutDuplicatingAccounts() throws Exception {
		var credentials = credentials();
		try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
			var start = new CountDownLatch(1);
			Callable<Integer> register = () -> {
				String csrf = csrfCookie();
				start.await();
				return client.post()
					.uri("/api/auth/register")
					.cookie("XSRF-TOKEN", csrf)
					.header("X-XSRF-TOKEN", csrf)
					.contentType(MediaType.APPLICATION_JSON)
					.body(credentials)
					.exchange()
					.returnResult(Void.class)
					.getStatus()
					.value();
			};
			var first = executor.submit(register);
			var second = executor.submit(register);
			start.countDown();
			assertEquals(List.of(204, 409),
					java.util.stream.Stream.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS))
						.sorted()
						.toList());
		}
	}

	@Test
	void failedCharacterCreationTransactionRollsBack() {
		var credentials = credentials();
		register(credentials);
		long accountId = accountQueries.accountId(credentials.get("username"));
		assertThrows(IllegalStateException.class, () -> transactions.run(() -> {
			characters.create(accountId, "回滚" + unique(), "MAGE");
			throw new IllegalStateException("模拟后续步骤失败");
		}));
		assertNull(characterQueries.find(accountId));
	}

}
