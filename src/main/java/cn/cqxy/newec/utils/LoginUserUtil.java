package cn.cqxy.newec.utils;

import cn.cqxy.newec.brand.entity.RichBrandSysUser;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/12/6 22:43
 * @description: TODO
 */
public class LoginUserUtil {
    private static final ThreadLocal<RichBrandSysUser> currentUser = new ThreadLocal<>();

    public static void setCurrentUser(RichBrandSysUser user) {
        currentUser.set(user);
    }

    public static RichBrandSysUser getCurrentUser() {
        return currentUser.get();
    }

    public static Long getCurrentUserId() {
        RichBrandSysUser u = currentUser.get();
        return u != null ? u.getId() : null;
    }

    public static String getCurrentUserAccount() {
        RichBrandSysUser u = currentUser.get();
        return u != null ? u.getAccount() : null;
    }

    public static String getCurrentUserName() {
        RichBrandSysUser u = currentUser.get();
        return u != null ? u.getUserName() : null;
    }

    public static void clear() {
        currentUser.remove();
    }


}
