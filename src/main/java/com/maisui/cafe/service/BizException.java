package com.maisui.cafe.service;

/** 业务规则校验失败，消息可直接展示给使用者。 */
public class BizException extends RuntimeException {

    public BizException(String message) {
        super(message);
    }
}
