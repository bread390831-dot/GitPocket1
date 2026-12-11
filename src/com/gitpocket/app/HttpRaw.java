package com.gitpocket.app;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/**
 * 很薄的 HTTPS 请求实现，只用于 PATCH。
 * Android 的 HttpURLConnection 不支持 PATCH，所以这里直接走 TLS socket。
 */
public final class HttpRaw {
    public static class Response {
        public int code;
        public String body = "";
    }

    private HttpRaw() {}

    public static Response request(String method, String url, Map<String, String> headers, byte[] body)
            throws Exception {
        URI uri = URI.create(url);
        String host = uri.getHost();
        if (host == null) throw new IOException("地址无效：" + url);
        int port = uri.getPort() > 0 ? uri.getPort() : 443;
        String path = uri.getRawPath();
        if (path == null || path.isEmpty()) path = "/";
        if (uri.getRawQuery() != null) path += "?" + uri.getRawQuery();

        Socket raw = new Socket();
        SSLSocket ssl = null;
        try {
            raw.connect(new InetSocketAddress(host, port), 20000);
            raw.setSoTimeout(40000);
            SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
            ssl = (SSLSocket) factory.createSocket(raw, host, port, true);
            SSLParameters params = ssl.getSSLParameters();
            params.setEndpointIdentificationAlgorithm("HTTPS");
            ssl.setSSLParameters(params);
            ssl.startHandshake();

            StringBuilder head = new StringBuilder();
            head.append(method).append(' ').append(path).append(" HTTP/1.1\r\n");
            head.append("Host: ").append(host).append("\r\n");
            head.append("Connection: close\r\n");
            head.append("Accept-Encoding: identity\r\n");
            if (body != null) head.append("Content-Length: ").append(body.length).append("\r\n");
            if (headers != null) {
                for (Map.Entry<String, String> e : headers.entrySet()) {
                    head.append(e.getKey()).append(": ").append(e.getValue()).append("\r\n");
                }
            }
            head.append("\r\n");

            OutputStream out = ssl.getOutputStream();
            out.write(head.toString().getBytes(StandardCharsets.UTF_8));
            if (body != null) out.write(body);
            out.flush();

            InputStream in = ssl.getInputStream();
            String status = readLine(in);
            if (status == null || !status.startsWith("HTTP/")) {
                throw new IOException("服务器没有返回 HTTP 响应");
            }
            String[] sp = status.split(" ");
            if (sp.length < 2) throw new IOException("无法解析响应：" + status);
            Response r = new Response();
            r.code = Integer.parseInt(sp[1]);

            long length = -1;
            boolean chunked = false;
            String line;
            while ((line = readLine(in)) != null && !line.isEmpty()) {
                int c = line.indexOf(':');
                if (c <= 0) continue;
                String k = line.substring(0, c).trim().toLowerCase();
                String v = line.substring(c + 1).trim();
                if (k.equals("content-length")) {
                    try { length = Long.parseLong(v); } catch (Exception ignored) {}
                } else if (k.equals("transfer-encoding") && v.toLowerCase().contains("chunked")) {
                    chunked = true;
                }
            }

            byte[] data;
            if (r.code == 204 || r.code == 304) data = new byte[0];
            else if (chunked) data = readChunked(in);
            else if (length >= 0) data = readN(in, (int) Math.min(length, 8 * 1024 * 1024));
            else data = readAll(in);
            r.body = new String(data, StandardCharsets.UTF_8);
            return r;
        } finally {
            if (ssl != null) try { ssl.close(); } catch (IOException ignored) {}
            try { raw.close(); } catch (IOException ignored) {}
        }
    }

    public static Map<String, String> headers(String... kv) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put(kv[i], kv[i + 1]);
        return m;
    }

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        int c;
        boolean any = false;
        while ((c = in.read()) != -1) {
            any = true;
            if (c == '\n') break;
            if (c != '\r') bos.write(c);
        }
        if (!any && bos.size() == 0) return null;
        return new String(bos.toByteArray(), StandardCharsets.UTF_8);
    }

    private static byte[] readN(InputStream in, int n) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int left = n;
        while (left > 0) {
            int got = in.read(buf, 0, Math.min(buf.length, left));
            if (got < 0) break;
            bos.write(buf, 0, got);
            left -= got;
        }
        return bos.toByteArray();
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        return bos.toByteArray();
    }

    private static byte[] readChunked(InputStream in) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        while (true) {
            String line = readLine(in);
            if (line == null) break;
            int semi = line.indexOf(';');
            if (semi >= 0) line = line.substring(0, semi);
            line = line.trim();
            if (line.isEmpty()) continue;
            int size;
            try { size = Integer.parseInt(line, 16); } catch (Exception e) { break; }
            if (size == 0) {
                while (true) {
                    String trailer = readLine(in);
                    if (trailer == null || trailer.isEmpty()) break;
                }
                break;
            }
            bos.write(readN(in, size));
            readLine(in);
        }
        return bos.toByteArray();
    }
}
