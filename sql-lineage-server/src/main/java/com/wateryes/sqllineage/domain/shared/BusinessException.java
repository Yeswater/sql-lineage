package com.wateryes.sqllineage.domain.shared;

/**
 * 业务异常，统一异常处理
 *
 * @author wateryes
 */
public class BusinessException extends RuntimeException {

    private final BizCode bizCode;

    public BusinessException(BizCode bizCode) {
        super(bizCode.getMessage());
        this.bizCode = bizCode;
    }

    public BusinessException(BizCode bizCode, String detail) {
        super(detail);
        this.bizCode = bizCode;
    }

    public BizCode getBizCode() {
        return bizCode;
    }

    public int getCode() {
        return bizCode.getCode();
    }
}
