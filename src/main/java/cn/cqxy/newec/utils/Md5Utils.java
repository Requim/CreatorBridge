//
// Source code recreated from a .class file by IntelliJ IDEA
// (powered by FernFlower decompiler)
//

package cn.cqxy.newec.utils;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public class Md5Utils {
    private static final String[] hexDigits = new String[]{"0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "a", "b", "c", "d", "e", "f"};

    public Md5Utils() {
    }

    public static String MD5Encode(String source, String encoding, boolean uppercase) {
        String result = null;

        try {
            MessageDigest messageDigest = MessageDigest.getInstance("MD5");
            messageDigest.update(source.getBytes(encoding));
            result = toHexString(messageDigest.digest());
        } catch (Exception var5) {
            var5.printStackTrace();
        }

        return uppercase ? result.toUpperCase() : result;
    }

    public static String calcMD5(File file, boolean uppercase) {
        try {
            InputStream stream = Files.newInputStream(file.toPath(), StandardOpenOption.READ);
            Throwable var3 = null;

            try {
                MessageDigest digest = MessageDigest.getInstance("MD5");
                byte[] buf = new byte[8192];

                int len;
                while((len = stream.read(buf)) > 0) {
                    digest.update(buf, 0, len);
                }

                String result = toHexString(digest.digest());
                String var8 = uppercase ? result.toUpperCase() : result;
                return var8;
            } catch (Throwable var19) {
                var3 = var19;
                throw var19;
            } finally {
                if (stream != null) {
                    if (var3 != null) {
                        try {
                            stream.close();
                        } catch (Throwable var18) {
                            var3.addSuppressed(var18);
                        }
                    } else {
                        stream.close();
                    }
                }

            }
        } catch (IOException var21) {
            var21.printStackTrace();
            return "";
        } catch (NoSuchAlgorithmException var22) {
            var22.printStackTrace();
            return "";
        }
    }

    public static String calcMD5(InputStream stream, boolean uppercase) {
        try {
            MessageDigest digest = MessageDigest.getInstance("MD5");
            byte[] buf = new byte[8192];

            int len;
            while((len = stream.read(buf)) > 0) {
                digest.update(buf, 0, len);
            }

            String result = toHexString(digest.digest());
            return uppercase ? result.toUpperCase() : result;
        } catch (IOException var6) {
            var6.printStackTrace();
            return "";
        } catch (NoSuchAlgorithmException var7) {
            var7.printStackTrace();
            return "";
        }
    }

    public static String toHexString(byte[] data) {
        StringBuilder r = new StringBuilder(data.length * 2);
        byte[] var2 = data;
        int var3 = data.length;

        for(int var4 = 0; var4 < var3; ++var4) {
            byte b = var2[var4];
            r.append(hexDigits[b >> 4 & 15]);
            r.append(hexDigits[b & 15]);
        }

        return r.toString();
    }

    public static void main(String[] args) {
        String s = MD5Encode("g的頭號殺手受到更多人今年比熱容推哦怕。，美女吧有圖有美女额退回他妈呢热牛奶不用买,一天韩娜娜用他那不饿突然一句i.IU,YUMTRTBER", "UTF-8", true);
        System.out.println(s.length());
        System.out.println(s);
    }
}
