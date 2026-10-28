package cn.cqxy.newec.common.exception;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/12/13 12:56
 * @description: TODO
 */
public class FileUploadException extends RuntimeException {
    public FileUploadException(String message) {
        super(message);
    }
    public FileUploadException(String message, Throwable cause) {
        super(message, cause);
    }
}