
package org.webserver;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;

public class Response {
    private String version;
    private Status status;
    private HashMap<String, String> headers;
    private byte[] body;

    public Response(String version, Status status, HashMap<String, String> headers) {
        this.version = version;
        this.status = status;
        this.headers = headers;
        this.body = new byte[0];
    }

    public Response(String version, Status status, HashMap<String, String> headers, byte[] body) {
        this(version, status, headers);
        this.body = body;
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
