package cn.cqxy.newec.common.base.response;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serial;
import java.io.Serializable;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/12/4 22:21
 * @description: TODO
 */
@Getter
@Setter
@NoArgsConstructor
public class R<T> implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    //状态码，根据服务实际需求自定义
    private int status;
    private String resultCode;
    private String resultMessage;
    private T resultBody;

    public static <T> R<T> ok() {
        return build(BaseEnums.SUCCESS.status, BaseEnums.SUCCESS.resultCode, BaseEnums.SUCCESS.resultMessage, null);
    }

    public static <T> R<T> ok(T data) {
        return build(BaseEnums.SUCCESS.status, BaseEnums.SUCCESS.resultCode, BaseEnums.SUCCESS.resultMessage, data);
    }

    public static <T> R<T> ok(String msg, T data) {
        return build(BaseEnums.SUCCESS.status, BaseEnums.SUCCESS.resultCode, msg, data);
    }

    public static <T> R<T> fail() {
        return build(BaseEnums.FAILURE.status, BaseEnums.FAILURE.resultCode, BaseEnums.FAILURE.resultMessage, null);
    }

    public static <T> R<T> fail(T data) {
        return build(BaseEnums.FAILURE.status, BaseEnums.FAILURE.resultCode, BaseEnums.FAILURE.resultMessage, data);
    }

    public static <T> R<T> fail(BaseEnums baseEnums) {
        return build(baseEnums.status, baseEnums.resultCode, baseEnums.resultMessage, null);
    }

    public static <T> R<T> fail(BaseEnums baseEnums, String msg) {
        return build(baseEnums.status, baseEnums.resultCode, msg, null);
    }

    public static <T> R<T> fail(String msg) {
        return build(BaseEnums.FAILURE.status, BaseEnums.FAILURE.resultCode, msg, null);
    }

    public static <T> R<T> fail(String msg,T data) {
        return build(BaseEnums.FAILURE.status, BaseEnums.FAILURE.resultCode, msg, data);
    }

    public static <T> R<T> fail(int code, String rCode, String msg) {
        return build(code, rCode, msg, null);
    }

    public static <T> R<T> fail(BaseEnums baseEnums, String msg, T data) {
        return build(baseEnums.status, baseEnums.resultCode, msg, data);
    }

    private static <T> R<T> build(int code, String rCode, String msg, T data) {
        R<T> r = new R<>();
        r.setStatus(code);
        r.setResultCode(rCode);
        r.setResultMessage(msg);
        r.setResultBody(data);
        return r;
    }

}
