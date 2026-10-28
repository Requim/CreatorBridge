package cn.cqxy.newec.handler;


import cn.cqxy.newec.common.base.response.BaseEnums;
import cn.cqxy.newec.common.base.response.R;
import cn.cqxy.newec.common.exception.FileUploadException;
import cn.cqxy.newec.common.exception.ServiceException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.NestedRuntimeException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;

import java.util.Objects;
import java.util.stream.Collectors;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/12/4 22:38
 * @description: TODO
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {


    /**
     * 服务器异常, 500
     */
    //@ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    @ExceptionHandler(Exception.class)
    public R handelException(Exception e) {
        ErrorInfo(e);
        return R.fail(BaseEnums.FAILURE_BUSINESS, e.getMessage());
    }
    //@ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    @ExceptionHandler(UsernameNotFoundException.class)
    public R handelException(UsernameNotFoundException e) {
        ErrorInfo(e);
        return R.fail(BaseEnums.ERROR_PASSWORD);
    }

    /**
     * JSON格式错误或字段类型错误, 400
     */
    @ResponseStatus(value = HttpStatus.BAD_REQUEST)
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public R handleHttpMessageNotReadableException(NestedRuntimeException e) {
        ErrorInfo(e);
        return R.fail(BaseEnums.FAILURE_BUSINESS, e.getMessage());
    }

    /**
     * RequestBody 没有通过校验规则, 400
     */
    @ResponseStatus(value = HttpStatus.BAD_REQUEST)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public R handleMethodArgumentNotValidException(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(fieldError ->
                        Objects.isNull(fieldError) ? "null" : fieldError.getField() + ": " + fieldError.getDefaultMessage())
                .collect(Collectors.joining(", "));

        ErrorInfo(e);
        return R.fail(BaseEnums.FAILURE_BUSINESS, e.getMessage());
    }


    /**
     * 访问不存在的链接, 404
     */
    @ResponseStatus(HttpStatus.NOT_FOUND)
    @ExceptionHandler(NoHandlerFoundException.class)
    public R handelNoHandlerFoundException(NoHandlerFoundException e) {
        ErrorInfo(e);
        return R.fail(BaseEnums.FAILURE_INTERFACE);
    }


    /**
     * Service异常
     */
    @ExceptionHandler(ServiceException.class)
    public R handelServiceException(ServiceException e) {

        ErrorInfo(e);
        return R.fail(e.getCode(), e.getResultCode(), e.getMessage());
    }

    /**
     * FileUpload 异常
     */
    @ExceptionHandler(FileUploadException.class)
    public R handelFileUploadException(FileUploadException e) {

        ErrorInfo(e);
        return R.fail(BaseEnums.FAILURE_BUSINESS);
    }


    public void ErrorInfo(Exception e) {
        log.error("e.getLocalizedMessage():" + e.getLocalizedMessage()
                + "---e.getMessage():" + e.getMessage()
                + "---e.getCause():" + e.getCause()
                + "---e.getClass():" + e.getClass(), e);
    }
}
