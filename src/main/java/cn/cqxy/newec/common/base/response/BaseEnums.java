package cn.cqxy.newec.common.base.response;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.HashMap;
import java.util.Map;

@Getter
@AllArgsConstructor
public enum BaseEnums {
    /**
     * status定义
     * 200 成功 *****不允许占用
     * 300 重定向 *****不允许占用
     * 400 失败  业务异常使用 *****不允许占用
     * 500 服务器异常
     * 600 网络异常
     * 700 系统全局异常 *****不允许占用
     * 800 资源异常
     * 801 平台全局唯一验证使用
     * 900 权限异常
     * resultCode定义
     * 2001-2999 成功后根据各自业务实际情况给出的提示
     * 4001-4999 业务信息给出的异常(如 用户名不能为空)
     **/

    SUCCESS(200, "2001", "成功"),

    FAILURE(400, "4001", "失败"),

    PARAMETER_NOT_NULL(400, "4002", "参数不能为空"),

    FAILURE_BUSINESS(400, "4003", "业务异常,请稍后再试！"),

    FAILURE_SYSTEM(400, "4004", "服务器繁忙,请稍后再试！"),

    FAILURE_PARAMS(200, "4005", "参数错误！"),

    FAILURE_INTERFACE(400, "4006", "请求地址不存在"),

    FAILURE_UNKNOW(400, "4007", "系统发生未知错误"),

    FAILURE_EXIST(200, "4008", "当前查询值已存在"),

    NO_DATA(200, "4009", "未查询到数据"),

    /**
     * op模块用户
     */
    FAILURE_USER(200, "4010", "用户操作异常"),

    NO_AUTHORIZATION(403, "403", "没有操作权限"),

    UN_AUTHORIZATION(401, "401", "请先登录"),

    ERROR(700, "700", "系统异常"),

    ERROR_PASSWORD(500, "500", "请填写账号或密码"),

    UNLAWFUL_REQUEST(402, "402", "非法请求"),
    EMAIL(405, "500", "邮箱登录异常请检查账号密码信息"),
    PROTOCOL_ERROR(406,"406" ,"邮件协议异常" ),

    IO_ERROR(407,"407" ,"文件读取异常" ),
    SIZE_ERROR(408, "408", "数据大小请限制在100条内"),
    VERIFIED(409, "409", "二维码已验证");

    public final int status;

    public final String resultCode;

    public final String resultMessage;

    private final static Map<String, String> allMap = new HashMap<>();

    static {
        for (BaseEnums enums : BaseEnums.values()) {
            allMap.put(enums.resultCode, enums.resultCode);
        }
    }

    public String desc(String resultCode) {
        return allMap.get(resultCode);
    }
}
