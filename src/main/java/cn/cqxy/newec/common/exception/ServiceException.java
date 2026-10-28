package cn.cqxy.newec.common.exception;

import cn.cqxy.newec.common.base.response.BaseEnums;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/12/4 22:26
 * @description: TODO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@AllArgsConstructor
public class ServiceException extends RuntimeException{
    private int code;
    private String resultCode;
    private String message;

    public ServiceException() {
        super();
    }

    public ServiceException(BaseEnums baseEnum, String message) {
        this.code = baseEnum.status;
        this.resultCode = baseEnum.resultCode;
        this.message = message;
    }
}
