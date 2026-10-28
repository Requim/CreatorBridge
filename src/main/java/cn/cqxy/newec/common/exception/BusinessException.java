package cn.cqxy.newec.common.exception;

import cn.cqxy.newec.common.base.response.BaseEnums;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/12/8 22:38
 * @description: TODO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@AllArgsConstructor
public class BusinessException extends RuntimeException{
    private int code;
    private String resultCode;
    private String message;
    public BusinessException() {
        super();
    }
    public BusinessException(String message) {
        this.code = BaseEnums.FAILURE_BUSINESS.status;
        this.resultCode = BaseEnums.FAILURE_BUSINESS.resultCode;
        this.message = message;
    }
}
