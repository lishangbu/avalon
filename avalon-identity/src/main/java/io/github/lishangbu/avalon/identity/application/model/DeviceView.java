package io.github.lishangbu.avalon.identity.application.model;

/** 公开设备编号用于撤销会话，会话 Cookie 值仅由 Spring Session 管理。 */
public record DeviceView(String id, String label, boolean current) {
}
