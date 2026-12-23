package io.github.lishangbu.avalon.identity.api.model;

/**
 * 注册入参含敏感密码，仅用于当前请求。
 */
public record AuthCredentials(String username, String password) {
}
