package io.github.lishangbu.avalon.app;

import io.github.lishangbu.avalon.AvalonApplication;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.transaction.PlatformTransactionManager;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * 全部真实集成测试共用隔离容器和随机 HTTP 端口，不读取 local 数据库。 不为测试类包裹自动回滚事务：并发请求及跨服务提交必须真实发生。
 */
@SpringBootTest(classes = AvalonApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@AutoConfigureRestTestClient
@Import(TestDoubles.class)
abstract class SpringIntegrationTest {

	@ServiceConnection
	static final PostgreSQLContainer DATABASE = new PostgreSQLContainer("postgres:18.6-trixie")
		.withUrlParam("socketTimeout", "60");
	static {
		DATABASE.start();
	}

	/** 只在测试上下文替换启动入口，业务事务测试不受后台扫描干扰；打包进程仍运行真实调度。 */
	@MockitoBean(name = "maintenanceStartup")
	ApplicationRunner maintenanceStartup;

	@LocalServerPort
	int port;

	@Autowired
	PlatformTransactionManager transactionManager;

	TestTransactions transactions;

	@Autowired
	RestTestClient client;

	@Autowired
	io.github.lishangbu.avalon.identity.application.command.RegistrationService sessionRegistrations;

	String registerAndLogin(String username, String password, String device) {
		sessionRegistrations.register(username, password);
		return login(username, password, device);
	}

	String csrfCookie() {
		var response = client.get()
			.uri("/api/auth/csrf")
			.exchange()
			.expectStatus()
			.isNoContent()
			.returnResult(Void.class);
		return response.getResponseCookies().getFirst("XSRF-TOKEN").getValue();
	}

	org.springframework.test.web.servlet.client.EntityExchangeResult<byte[]> loginResponse(String username,
			String password, String device) {
		var form = new org.springframework.util.LinkedMultiValueMap<String, String>();
		form.add("username", username);
		form.add("password", password);
		form.add("device", device);
		String csrf = csrfCookie();
		return client.post()
			.uri("/api/auth/login")
			.contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
			.cookie("XSRF-TOKEN", csrf)
			.header("X-XSRF-TOKEN", csrf)
			.body(form)
			.exchange()
			.expectBody()
			.returnResult();
	}

	String login(String username, String password, String device) {
		var response = loginResponse(username, password, device);
		org.junit.jupiter.api.Assertions.assertEquals(204, response.getStatus().value());
		return "SESSION=" + response.getResponseCookies().getFirst("SESSION").getValue() + "; XSRF-TOKEN="
				+ csrfCookie();
	}

	void sessionHeaders(org.springframework.http.HttpHeaders headers, String cookies) {
		headers.set(org.springframework.http.HttpHeaders.COOKIE, cookies);
		headers.set("X-XSRF-TOKEN", cookies.substring(cookies.indexOf("; XSRF-TOKEN=") + "; XSRF-TOKEN=".length()));
	}

	void csrfHeaders(org.springframework.http.HttpHeaders headers) {
		String csrf = csrfCookie();
		headers.set(org.springframework.http.HttpHeaders.COOKIE, "XSRF-TOKEN=" + csrf);
		headers.set("X-XSRF-TOKEN", csrf);
	}

	@Autowired
	JsonMapper jsonMapper;

	@BeforeEach
	void prepareInfrastructure() {
		transactions = new TestTransactions(transactionManager);
		TestDoubles.reset();
	}

	@AfterEach
	void restoreInfrastructure() {
		TestDoubles.reset();
	}

}
