package org.webserver;

public class Controller {
    public static Response routeAndProcess(Request request) {
        switch (request.getMethod()) {
            case GET: return Service.get(request);
            case PUT: return Service.put(request);
            case POST: return Service.post(request);
            default: return new Response(Status.METHOD_NOT_ALLOWED, "Invalid Method", null);
        }
    }
}
