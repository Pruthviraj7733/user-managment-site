package com.nexora.util;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

public final class ValidationUtil {
    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private ValidationUtil() {}
    public static boolean isValidName(String x){return x!=null&&!x.isBlank()&&x.strip().length()>=2&&x.strip().length()<=100&&x.chars().noneMatch(Character::isISOControl);}
    public static boolean isValidEmail(String x){return x!=null&&x.length()<=255&&EMAIL.matcher(x).matches();}
    public static boolean isValidPassword(String x){return x!=null&&!x.isBlank()&&x.length()>=12&&x.getBytes(StandardCharsets.UTF_8).length<=72;}
    public static boolean isValidRole(String x){return x!=null&&Set.of("ADMIN","HR","EMPLOYEE","USER").contains(x);}
    public static boolean isValidStatus(String x){return x!=null&&Set.of("ACTIVE","INACTIVE").contains(x);}
    public static boolean isValidId(Long id){return id!=null&&id>0;}
    public static String normalizeEmail(String x){return x==null?null:x.strip().toLowerCase(Locale.ROOT);}
    public static String normalizeName(String x){return x==null?null:x.strip();}
}
