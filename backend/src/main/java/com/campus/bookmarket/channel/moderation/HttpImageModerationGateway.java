package com.campus.bookmarket.channel.moderation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.net.ssl.SNIHostName;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * 通用 HTTP 图片审核适配器：对接任意实现约定协议的内容安全服务。
 *
 * <p>请求：POST {@code IMAGE_MODERATION_ENDPOINT}，Header
 * {@code Authorization: Bearer <IMAGE_MODERATION_API_KEY>}，JSON：
 * <pre>{"userId":1,"filename":"a.png","contentType":"image/png","size":123,"contentBase64":"..."}</pre>
 * 响应：{@code {"action":"APPROVE|MANUAL_REVIEW|REJECT","labels":["..."],"reason":"..."}}。</p>
 *
 * <p>安全约束：</p>
 * <ul>
 *   <li>endpoint 必须是 https 公网地址（拒绝 localhost/私网/链路本地/云元数据）；</li>
 *   <li>启动时解析一次并固定 IP，之后所有请求直连该 IP，<b>不再重新解析域名</b>，
 *       防止 DNS 重绑定在校验与连接之间把流量指向内网；</li>
 *   <li>TLS 握手仍以原始域名做 SNI 与证书校验（不是 IP），避免关掉证书验证；</li>
 *   <li>不跟随重定向，限制响应体大小；网络异常/超时/超限一律转人工审核，不自动放行。</li>
 * </ul>
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.channel.moderation.provider", havingValue = "http")
public class HttpImageModerationGateway implements ImageModerationGateway {

    private final ObjectMapper mapper = new ObjectMapper();

    @Value("${app.channel.moderation.http.endpoint:}")
    private String endpoint;

    @Value("${app.channel.moderation.http.api-key:}")
    private String apiKey;

    @Value("${app.channel.moderation.http.timeout-ms:3000}")
    private long timeoutMs;

    @Value("${app.channel.moderation.http.max-response-bytes:65536}")
    private long maxResponseBytes;

    /** 域名解析器：包内可见，单测可替换以模拟 DNS 重绑定。 */
    Function<String, InetAddress[]> resolver = host -> {
        try {
            return InetAddress.getAllByName(host);
        } catch (UnknownHostException e) {
            throw new IllegalStateException("DNS 解析失败", e);
        }
    };

    /** 实际传输实现：包内可见，单测注入后断言连接目标是固定 IP。 */
    Transport transport = this::postPinned;

    private URI endpointUri;
    private InetAddress pinnedAddress;
    private String pinnedHost;

    /** 一次 HTTP 调用结果；body 最多为 limit+1 字节，便于判断是否超限。 */
    record Response(int status, byte[] body) {
    }

    interface Transport {
        Response post(URI uri, InetAddress address, byte[] body, int timeoutMs, int maxBytes) throws IOException;
    }

    @PostConstruct
    void init() {
        if (!StringUtils.hasText(endpoint) || !StringUtils.hasText(apiKey)) {
            throw new IllegalStateException("图片审核渠道配置不完整：需要 IMAGE_MODERATION_ENDPOINT 与 "
                    + "IMAGE_MODERATION_API_KEY（IMAGE_MODERATION_PROVIDER=http）");
        }
        if (maxResponseBytes <= 0 || maxResponseBytes > 1_048_576) {
            throw new IllegalStateException("IMAGE_MODERATION_MAX_RESPONSE_BYTES 必须在 1..1048576 之间");
        }
        endpointUri = parseEndpoint(endpoint);
        pinnedHost = normalizeHost(endpointUri.getHost());
        checkHostName(pinnedHost);
        // 只在这里解析一次：后续请求直连固定 IP，DNS 变化不会改变实际连接目标。
        pinnedAddress = pinAddress(pinnedHost);
        log.info("image_moderation_http_ready endpoint={} pinnedIp={} timeoutMs={} maxResponseBytes={}",
                endpoint, pinnedAddress.getHostAddress(), timeoutMs, maxResponseBytes);
    }

    @Override
    public String provider() {
        return "http";
    }

    @Override
    public Result check(ImageCommand command) {
        try {
            if (endpointUri == null || pinnedAddress == null) {
                return new Result(Action.MANUAL_REVIEW, List.of(), "审核服务未初始化，转人工");
            }
            ObjectNode body = mapper.createObjectNode();
            body.put("userId", command.userId());
            body.put("filename", command.filename());
            body.put("contentType", command.contentType());
            body.put("size", command.size());
            body.put("contentBase64", Base64.getEncoder().encodeToString(command.content()));
            byte[] payload = mapper.writeValueAsBytes(body);
            int limit = (int) Math.min(maxResponseBytes, 1_048_576);
            Response response = transport.post(endpointUri, pinnedAddress, payload,
                    (int) Math.max(500, timeoutMs), limit);
            if (response.status() / 100 != 2) {
                log.warn("image_moderation_http_failed status={}", response.status());
                return new Result(Action.MANUAL_REVIEW, List.of(),
                        "审核服务返回 " + response.status() + "，转人工");
            }
            byte[] data = response.body();
            if (data.length > limit) {
                log.warn("image_moderation_http_body_too_large limit={}", limit);
                return new Result(Action.MANUAL_REVIEW, List.of(), "审核服务响应体过大，转人工");
            }
            JsonNode node = mapper.readTree(data);
            Action action = switch (node.path("action").asText("").toUpperCase(Locale.ROOT)) {
                case "APPROVE" -> Action.APPROVE;
                case "REJECT" -> Action.REJECT;
                default -> Action.MANUAL_REVIEW;
            };
            List<String> labels = new ArrayList<>();
            node.path("labels").forEach(item -> labels.add(item.asText()));
            return new Result(action, labels, node.path("reason").asText(null));
        } catch (Exception e) {
            // 无法确认安全时不自动放行，转入管理员队列。
            log.warn("image_moderation_http_error error={}", e.getMessage());
            return new Result(Action.MANUAL_REVIEW, List.of(), "审核服务暂不可用，转人工");
        }
    }

    /**
     * 直连固定 IP 的 HTTPS 请求：TCP 连到已校验的 IP，TLS 用原始域名做 SNI 与证书校验，
     * Host 头保持原始域名，因此不会被 DNS 重绑定劫持到内网，同时不会降低证书校验强度。
     */
    private Response postPinned(URI uri, InetAddress address, byte[] body, int timeoutMs, int maxBytes)
            throws IOException {
        String host = normalizeHost(uri.getHost());
        int port = uri.getPort() == -1 ? 443 : uri.getPort();
        String hostHeader = port == 443 ? uri.getHost() : uri.getHost() + ":" + port;
        Socket raw = new Socket();
        try {
            raw.connect(new InetSocketAddress(address, port), timeoutMs);
            raw.setSoTimeout(timeoutMs);
            SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
            SSLSocket ssl = (SSLSocket) factory.createSocket(raw, host, port, true);
            SSLParameters params = ssl.getSSLParameters();
            params.setEndpointIdentificationAlgorithm("HTTPS");
            if (!isIpLiteral(host)) {
                params.setServerNames(List.of(new SNIHostName(host)));
            }
            ssl.setSSLParameters(params);
            ssl.startHandshake();

            String path = uri.getRawPath();
            if (path == null || path.isEmpty()) {
                path = "/";
            }
            if (uri.getRawQuery() != null) {
                path = path + "?" + uri.getRawQuery();
            }
            String head = "POST " + path + " HTTP/1.1\r\n"
                    + "Host: " + hostHeader + "\r\n"
                    + "Content-Type: application/json\r\n"
                    + "Authorization: Bearer " + apiKey + "\r\n"
                    + "Content-Length: " + body.length + "\r\n"
                    + "Connection: close\r\n\r\n";
            OutputStream out = ssl.getOutputStream();
            out.write(head.getBytes(StandardCharsets.ISO_8859_1));
            out.write(body);
            out.flush();
            return readResponse(new BufferedInputStream(ssl.getInputStream()), maxBytes);
        } finally {
            try {
                raw.close();
            } catch (IOException ignored) {
            }
        }
    }

    /** 解析状态行/响应头/响应体；chunked 也支持，累计超过上限即停止读取。 */
    private Response readResponse(InputStream rawIn, int maxBytes) throws IOException {
        BufferedInputStream in = rawIn instanceof BufferedInputStream buffered ? buffered
                : new BufferedInputStream(rawIn);
        String statusLine = readLine(in, 8192);
        if (statusLine == null || statusLine.isEmpty()) {
            throw new IOException("审核服务返回空响应");
        }
        String[] parts = statusLine.split(" ", 3);
        if (parts.length < 2) {
            throw new IOException("审核服务响应状态行非法");
        }
        int status = Integer.parseInt(parts[1]);
        Map<String, String> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        while (true) {
            String line = readLine(in, 8192);
            if (line == null || line.isEmpty()) {
                break;
            }
            int idx = line.indexOf(':');
            if (idx > 0) {
                headers.putIfAbsent(line.substring(0, idx).trim(), line.substring(idx + 1).trim());
            }
        }
        int limit = maxBytes + 1;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        String transferEncoding = headers.get("Transfer-Encoding");
        if (transferEncoding != null && transferEncoding.toLowerCase(Locale.ROOT).contains("chunked")) {
            while (out.size() < limit) {
                String sizeLine = readLine(in, 256);
                if (sizeLine == null) {
                    break;
                }
                int semi = sizeLine.indexOf(';');
                int size = Integer.parseInt((semi >= 0 ? sizeLine.substring(0, semi) : sizeLine).trim(), 16);
                if (size == 0) {
                    while (true) {
                        String trailer = readLine(in, 8192);
                        if (trailer == null || trailer.isEmpty()) {
                            break;
                        }
                    }
                    break;
                }
                copyLimited(in, out, size, limit);
                readLine(in, 2);
            }
        } else {
            String contentLength = headers.get("Content-Length");
            int length = contentLength == null ? limit : Math.min(Integer.parseInt(contentLength), limit);
            copyLimited(in, out, length, limit);
        }
        return new Response(status, out.toByteArray());
    }

    private void copyLimited(InputStream in, ByteArrayOutputStream out, int length, int limit) throws IOException {
        byte[] buffer = new byte[8192];
        int remaining = length;
        while (remaining > 0 && out.size() < limit) {
            int read = in.read(buffer, 0, Math.min(buffer.length, remaining));
            if (read < 0) {
                break;
            }
            out.write(buffer, 0, read);
            remaining -= read;
        }
    }

    private String readLine(InputStream in, int maxBytes) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        int c;
        while ((c = in.read()) >= 0) {
            if (c == '\n') {
                break;
            }
            if (c != '\r') {
                if (buffer.size() >= maxBytes) {
                    throw new IOException("审核服务响应头过长");
                }
                buffer.write(c);
            }
        }
        if (c < 0 && buffer.size() == 0) {
            return null;
        }
        return buffer.toString(StandardCharsets.ISO_8859_1);
    }

    /**
     * endpoint 安全校验：强制 https、禁止 userInfo、禁止 localhost/私网/链路本地/云元数据地址。
     * 所有解析结果都必须是公网地址，避免 DNS 重绑定把请求指向内网。
     */
    static void validateEndpoint(String endpoint) {
        URI uri = parseEndpoint(endpoint);
        String host = normalizeHost(uri.getHost());
        checkHostName(host);
        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(host);
        } catch (Exception e) {
            throw new IllegalStateException("IMAGE_MODERATION_ENDPOINT 主机无法解析");
        }
        for (InetAddress address : addresses) {
            if (!isPublicAddress(address)) {
                throw new IllegalStateException("IMAGE_MODERATION_ENDPOINT 禁止指向内网/回环/链路本地地址");
            }
        }
    }

    private static URI parseEndpoint(String endpoint) {
        URI uri;
        try {
            uri = URI.create(endpoint.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("IMAGE_MODERATION_ENDPOINT 不是合法 URL");
        }
        if (!"https".equalsIgnoreCase(uri.getScheme())) {
            throw new IllegalStateException("IMAGE_MODERATION_ENDPOINT 必须使用 https");
        }
        if (uri.getUserInfo() != null) {
            throw new IllegalStateException("IMAGE_MODERATION_ENDPOINT 禁止携带 userInfo");
        }
        if (!StringUtils.hasText(uri.getHost())) {
            throw new IllegalStateException("IMAGE_MODERATION_ENDPOINT 缺少主机名");
        }
        return uri;
    }

    private static String normalizeHost(String host) {
        if (host.startsWith("[") && host.endsWith("]")) {
            return host.substring(1, host.length() - 1);
        }
        return host;
    }

    private static void checkHostName(String host) {
        String lower = host.toLowerCase(Locale.ROOT);
        if (lower.equals("localhost") || lower.endsWith(".localhost") || lower.endsWith(".local")
                || lower.equals("metadata") || lower.equals("metadata.google.internal")) {
            throw new IllegalStateException("IMAGE_MODERATION_ENDPOINT 禁止使用内网/元数据地址");
        }
    }

    /** 解析并校验全部地址后固定第一个公网 IP；解析结果里只要有一个内网地址就拒绝。 */
    private InetAddress pinAddress(String host) {
        InetAddress[] addresses;
        try {
            addresses = resolver.apply(host);
        } catch (Exception e) {
            throw new IllegalStateException("IMAGE_MODERATION_ENDPOINT 主机无法解析");
        }
        if (addresses == null || addresses.length == 0) {
            throw new IllegalStateException("IMAGE_MODERATION_ENDPOINT 主机无法解析");
        }
        for (InetAddress address : addresses) {
            if (!isPublicAddress(address)) {
                throw new IllegalStateException("IMAGE_MODERATION_ENDPOINT 禁止指向内网/回环/链路本地地址");
            }
        }
        return addresses[0];
    }

    private static boolean isIpLiteral(String host) {
        return host.indexOf(':') >= 0 || host.matches("\\d{1,3}(\\.\\d{1,3}){3}");
    }

    static boolean isPublicAddress(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress()) {
            return false;
        }
        byte[] raw = address.getAddress();
        if (raw.length == 4) {
            int first = raw[0] & 0xFF;
            int second = raw[1] & 0xFF;
            if (first == 0 || first == 10 || first == 127) {
                return false;
            }
            if (first == 169 && second == 254) {
                return false;
            }
            if (first == 172 && second >= 16 && second <= 31) {
                return false;
            }
            if (first == 192 && second == 168) {
                return false;
            }
            if (first == 100 && second >= 64 && second <= 127) {
                return false;
            }
            return !(first == 198 && (second == 18 || second == 19));
        }
        if (raw.length == 16) {
            int first = raw[0] & 0xFF;
            if ((first & 0xFE) == 0xFC) {
                return false;
            }
            return !(first == 0xFE && (raw[1] & 0xC0) == 0x80);
        }
        return true;
    }
}
