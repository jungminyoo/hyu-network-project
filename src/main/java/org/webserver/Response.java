
package org.webserver;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;

public class Response {
    private String version;
    private Status status;
    private HashMap<String, String> headers;
    private byte[] body;

    private Response(String version, Status status, HashMap<String, String> headers, byte[] body) {
        this.version = version;
        this.status = status;
        this.headers = headers;
        this.body = body != null ? body : new byte[0];

        // Add Content-Length to header
        this.headers.put("Content-Length", String.valueOf(this.body.length));
    }

    // Response with basic settings - byte array version
    public Response(Status status, byte[] body, String contentType) {
        this(
                "HTTP/1.1",
                status,
                status.getCode() >= 400
                        ? createErrorHeaders()
                        : createSuccessHeaders(contentType),
                body
        );
    }

    // Response with basic settings - string version
    public Response(Status status, String body, String contentType) {
        this(status, body.getBytes(StandardCharsets.UTF_8), contentType);
    }

    public static Response parseResponse(InputStream inFromServer) throws IOException {
        // Status Line Field
        String line = ServerUtils.readLine(inFromServer);
        String[] statusLine = line.split(" ", 3);

        if (statusLine.length != 3)
            throw new IOException("Invalid Response Status Line");

        String version = statusLine[0];
        Status status = Status.fromCode(Integer.parseInt(statusLine[1]));

        // Headers Field
        HashMap<String, String> responseHeaders = new HashMap<>();

        while (!(line = ServerUtils.readLine(inFromServer)).isEmpty()) {
            String[] splittedHeaderLine = line.split(":", 2);

            if (splittedHeaderLine.length != 2)
                throw new IOException("Invalid Response Header");

            responseHeaders.put(
                    splittedHeaderLine[0].trim(),
                    splittedHeaderLine[1].trim()
            );
        }

        // Body Field
        int contentLength = 0;

        for (String key : responseHeaders.keySet()) {
            if (key.equalsIgnoreCase("Content-Length")) {
                contentLength = Integer.parseInt(responseHeaders.get(key));
                break;
            }
        }

        if (contentLength < 0)
            throw new IOException("Invalid Content-Length");

        byte[] body = new byte[contentLength];
        int read = 0;

        while (read < contentLength) {
            int currentRead = inFromServer.read(body, read, contentLength - read);

            if (currentRead == -1)
                throw new EOFException("Incomplete Response Body");

            read += currentRead;
        }

        return new Response(version, status, responseHeaders, body);
    }

    public byte[] toMessage() throws IOException {
        ByteArrayOutputStream message = new ByteArrayOutputStream();

        // Status Line
        StringBuilder header = new StringBuilder();
        header.append(version).append(" ")
                .append(status.getCode()).append(" ")
                .append(status.getReasonPhrase()).append("\r\n");

        // Headers
        for (String key : headers.keySet()) {
            header.append(key).append(": ")
                    .append(headers.get(key)).append("\r\n");
        }

        // Empty Line
        header.append("\r\n");

        // Header + Body
        message.write(header.toString().getBytes(StandardCharsets.ISO_8859_1));
        message.write(body);

        return message.toByteArray();
    }

    private static HashMap<String, String> createDefaultHeaders() {
        HashMap<String, String> headers = new HashMap<>();

        headers.put("Date", DateTimeFormatter.RFC_1123_DATE_TIME.format(ZonedDateTime.now(ZoneOffset.UTC)));
        headers.put("Server", "MyWebServer/1.0");
        headers.put("Connection", "close");

        return headers;
    }

    private static HashMap<String, String> createSuccessHeaders(String contentType) {
        HashMap<String, String> headers = createDefaultHeaders();

        // Default Content-Type is text/html
        headers.put("Content-Type", contentType != null ? contentType : "text/html; charset=UTF-8");

        return headers;
    }

    private static HashMap<String, String> createErrorHeaders() {
        HashMap<String, String> headers = createDefaultHeaders();

        headers.put("Content-Type", "text/plain; charset=UTF-8");
        headers.put("Cache-Control", "no-store");

        return headers;
    }

    @Override
    public String toString() {
        return "----------\n<Response>" +
                "\n[Status Line] " + this.version + " " + this.status.getCode() + " " + this.status.getReasonPhrase() +
                "\n[Headers] " + headers +
                "\n[Body]\n" + new String(body, StandardCharsets.UTF_8) +
                "\n----------\n";
    }

    public String getVersion() {
        return this.version;
    }

    public Status getStatus() {
        return this.status;
    }

    public HashMap<String, String> getHeaders() {
        return this.headers;
    }

    public byte[] getBody() {
        return this.body;
    }
}
