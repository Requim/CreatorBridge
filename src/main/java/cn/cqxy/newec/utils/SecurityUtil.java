package cn.cqxy.newec.utils;

import cn.cqxy.newec.brand.entity.RichBrandSysUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * @author 12515
 * @version 1.0
 * @date 2026/1/8 14:29
 * @description: TODO
 */
public class SecurityUtil {
    public static RichBrandSysUser getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return null;
        }
        Object principal = auth.getPrincipal();
        if (principal instanceof RichBrandSysUser) {
            return (RichBrandSysUser) principal;
        }
        return null;
    }


    public static Long getCurrentUserId() {
        RichBrandSysUser u = getCurrentUser();
        return u != null ? u.getId() : null;
    }

    public static String getCurrentUserAccount() {
        RichBrandSysUser u = getCurrentUser();
        return u != null ? u.getAccount() : null;
    }

    public static String getCurrentUserName() {
        RichBrandSysUser u = getCurrentUser();
        return u != null ? u.getUserName() : null;
    }
}
