package com.campus.bookmarket.util;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.util.StringUtils;

import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;

/**
 * 客户端 IP 解析：只有请求来自可信代理（CIDR 白名单）时才读取
 * X-Forwarded-For / X-Real-IP，否则一律使用 TCP 连接地址，防止伪造头绕过限流。
 */
public final class IpUtil {

    private static volatile List<Cidr> trusted = List.of();

    private IpUtil() {
    }

    public static void configure(String cidrs) {
        List<Cidr> list = new ArrayList<>();
        if (StringUtils.hasText(cidrs)) {
            for (String part : cidrs.split(",")) {
                String value = part.trim();
                if (!value.isEmpty()) {
                    try {
                        list.add(Cidr.parse(value));
                    } catch (Exception ignored) {
                        // 非法配置在启动校验中提示，这里跳过避免影响请求
                    }
                }
            }
        }
        trusted = List.copyOf(list);
    }

    public static String getIp(HttpServletRequest request) {
        return resolve(request.getRemoteAddr(),
                request.getHeader("X-Forwarded-For"), request.getHeader("X-Real-IP"));
    }

    /**
     * 从代理链右侧向左解析：只有当前地址是可信代理时才继续取左侧地址，
     * 返回第一个不可信地址（真实客户端）。整条链都可信时返回最左侧地址。
     */
    static String resolve(String remote, String forwardedFor, String realIp) {
        if (!isTrusted(remote)) {
            return remote;
        }
        if (StringUtils.hasText(forwardedFor) && !"unknown".equalsIgnoreCase(forwardedFor)) {
            String[] parts = forwardedFor.split(",");
            String current = remote;
            for (int i = parts.length - 1; i >= 0; i--) {
                String candidate = parts[i].trim();
                if (!isTrusted(current)) {
                    return current;
                }
                current = candidate;
            }
            return current;
        }
        if (StringUtils.hasText(realIp) && !"unknown".equalsIgnoreCase(realIp)) {
            return realIp.trim();
        }
        return remote;
    }

    public static String getIpOrLocal() {
        var attrs = org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
        if (attrs instanceof org.springframework.web.context.request.ServletRequestAttributes sra) {
            return getIp(sra.getRequest());
        }
        return "127.0.0.1";
    }

    private static boolean isTrusted(String ip) {
        if (!StringUtils.hasText(ip)) {
            return false;
        }
        try {
            InetAddress address = InetAddress.getByName(ip);
            for (Cidr cidr : trusted) {
                if (cidr.matches(address)) {
                    return true;
                }
            }
        } catch (Exception ignored) {
            return false;
        }
        return false;
    }

    private record Cidr(byte[] network, int prefix) {
        static Cidr parse(String value) throws Exception {
            String[] parts = value.split("/");
            InetAddress address = InetAddress.getByName(parts[0]);
            int prefix = parts.length > 1 ? Integer.parseInt(parts[1]) : address.getAddress().length * 8;
            return new Cidr(address.getAddress(), prefix);
        }

        boolean matches(InetAddress candidate) {
            byte[] bytes = candidate.getAddress();
            if (bytes.length != network.length) {
                return false;
            }
            int full = prefix / 8;
            int rem = prefix % 8;
            for (int i = 0; i < full; i++) {
                if (bytes[i] != network[i]) {
                    return false;
                }
            }
            if (rem == 0) {
                return true;
            }
            int mask = 0xFF << (8 - rem);
            return (bytes[full] & mask) == (network[full] & mask);
        }
    }
}
