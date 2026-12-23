package io.github.lishangbu.avalon.identity.application.command;

import io.github.lishangbu.avalon.identity.persistence.entity.Account;
import io.github.lishangbu.avalon.identity.persistence.repository.AccountRepository;
import io.github.lishangbu.avalon.platform.BusinessException;
import org.springframework.stereotype.Component;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

/**
 * 独立 Spring 事务入口，用于写入已编码密码的新账号。
 */
@Component
@RequiredArgsConstructor
public class RegistrationWriter {

	private final AccountRepository accounts;

	@Transactional
	public void createAccount(String username, String passwordHash) {
		if (accounts.byUsername(username) != null)
			throw new BusinessException(409, "账号已存在");
		Account account = new Account();

		account.setUsername(username);
		account.setPasswordHash(passwordHash);
		account.setRoles("player");
		// 查重不能替代唯一约束：并发注册最终由数据库决定胜者。
		accounts.saveAndFlush(account);
	}

}
