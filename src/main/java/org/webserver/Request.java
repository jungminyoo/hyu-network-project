package org.webserver;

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
        }
        this.url = infos.get("url");
        this.version = infos.get("version");

        this.headers = headers;
    }

    public Request(HashMap<String, String> infos, HashMap<String, String> headers, byte[] body) {
        this(infos, headers);
        this.body = body;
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
