package org.webserver;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;

public class Request {
    private Method method;
    private String url;
    private String version;
    private HashMap<String, String> headers;
    private byte[] body;

    public Request(HashMap<String, String> infos, HashMap<String, String> headers) {
        switch (infos.get("method")) {
            case "GET": this.method = Method.GET; break;
            case "POST": this.method = Method.POST; break;
            case "PUT": this.method = Method.PUT; break;
            default: this.method = Method.OTHERS;
        }
        this.url = infos.get("url");
        this.version = infos.get("version");

        this.headers = headers;
    }

    public Request(HashMap<String, String> infos, HashMap<String, String> headers, byte[] body) {
        this(infos, headers);
        this.body = body;
    }

    public static Request parseRequest(InputStream inFromClient) throws IOException {
        // Request Line Field
        String line = ServerUtils.readLine(inFromClient);
        HashMap<String, String> infos = parseRequestLine(line);

        // Headers Field
        HashMap<String, String> requestHeaders = new HashMap<>();
        while (!(line = ServerUtils.readLine(inFromClient)).isEmpty())
            parseHeader(line, requestHeaders);

        // Body Field
        int contentLength = Integer.parseInt(requestHeaders.getOrDefault("content-length", "0"));
        if (contentLength < 0) throw new IllegalArgumentException("Invalid Content-Length");
        byte[] body = readBody(inFromClient, contentLength);

        // Make request object
        return new Request(infos, requestHeaders, body);
    }

    private static HashMap<String, String> parseRequestLine(String requestLine) {
        HashMap<String, String> requestLineMap = new HashMap<>();

        String[] splittedRequestLine = requestLine.split(" ");

        if (splittedRequestLine.length != 3)
            throw new IllegalArgumentException("Request line needs 3 values.");

        requestLineMap.put("method", splittedRequestLine[0]);
        requestLineMap.put("url", splittedRequestLine[1]);
        requestLineMap.put("version", splittedRequestLine[2]);

        return requestLineMap;
    }

    private static void parseHeader(String headerLine, HashMap<String, String> headers) {
        String[] splittedHeaderLine = headerLine.split(":", 2);

        if (splittedHeaderLine.length != 2)
            throw new IllegalArgumentException("Header line needs only key and value.");

        headers.put(
                splittedHeaderLine[0].trim().toLowerCase(),
                splittedHeaderLine[1].trim()
        );
    }

    private static byte[] readBody(InputStream in, int contentLength) throws IOException {
        byte[] body = new byte[contentLength];
        int read = 0;

        while (read < contentLength) {
            int currentRead = in.read(body, read, contentLength - read);
            if (currentRead == -1) throw new EOFException("Incompleted Request Body");
            read += currentRead;
        }

        return body;
    }

    public byte[] toMessage() throws IOException {
        ByteArrayOutputStream message = new ByteArrayOutputStream();

        // Request Line
        StringBuilder header = new StringBuilder();
        header.append(method).append(" ")
                .append(url).append(" ")
                .append(version).append("\r\n");

        // Headers
        for (String key : headers.keySet()) {
            header.append(key).append(": ")
                    .append(headers.get(key)).append("\r\n");
        }

        // Empty Line
        header.append("\r\n");

        // Header + Body
        message.write(header.toString().getBytes(StandardCharsets.ISO_8859_1));
        if (body != null) message.write(body);

        return message.toByteArray();
    }

    @Override
    public String toString() {
        return "----------\n<Request>" +
                "\n[Request Line] " + this.method + " " + this.url + " " + this.version +
                "\n[Headers] " + headers +
                "\n[Body]\n" + new String(body, StandardCharsets.UTF_8) +
                "\n----------\n";
    }

    public Method getMethod() {
        return this.method;
    }

    public String getUrl() {
        return this.url;
    }

    public String getVersion() {
        return this.version;
    }

    public HashMap<String, String> getHeaders() {
        return this.headers;
    }

    public byte[] getBody() {
        return this.body;
    }
}
