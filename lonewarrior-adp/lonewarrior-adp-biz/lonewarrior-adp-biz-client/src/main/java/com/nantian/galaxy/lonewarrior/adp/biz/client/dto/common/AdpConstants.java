package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common;

/**
 * 跨层共享常量定义，杜绝代码中出现魔法值。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
public final class AdpConstants {

    public static final String DEFAULT_SPACE_ID = "default";
    public static final String DEFAULT_USER_ID = "admin";
    public static final Integer NOT_DELETED = 0;
    public static final Integer DELETED = 1;
    public static final Integer DEFAULT_PAGE_NUMBER = 0;
    public static final Integer DEFAULT_PAGE_SIZE = 20;
    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_SPACE_ID = "X-Space-Id";
    public static final String HEADER_SESSION_ID = "X-Session-Id";
    public static final String HEADER_SERVER_VERSION = "Server-Version";
    public static final String SERVER_VERSION_V1 = "1.0.0";

    private AdpConstants() {
    }
}
