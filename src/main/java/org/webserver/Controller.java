package org.webserver;

public class Controller {
    public static Response routeAndProcess(Request request) {
        return switch (request.getMethod()) {
            case GET
                -> request.getUrl().equals("/health") ? Service.healthCheck() : Service.get(request);
            case PUT -> Service.put(request);
            case POST -> Service.post(request);
            default -> new Response(Status.METHOD_NOT_ALLOWED, "Invalid Method", null);
        };
    }
}
