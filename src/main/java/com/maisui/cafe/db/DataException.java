package com.maisui.cafe.db;

/** 数据访问层统一异常，避免把受检的 SQLException 扩散到界面层。 */
public class DataException extends RuntimeException {

    public DataException(String message, Throwable cause) {
        super(message, cause);
    }
}
