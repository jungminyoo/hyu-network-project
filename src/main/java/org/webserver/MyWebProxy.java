package org.webserver;

import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.HashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MyWebProxy {
    public static void main(String[] args) throws Exception {
        // Parse command line arguments
        HashMap<String, String> arguments = parseArgs(args);

        // Set proxy and backend ports
        int port = Integer.parseInt(arguments.getOrDefault("--port", "8080"));
        String servers = arguments.getOrDefault("--server", "9001");

        // Configure health checker & round robin
        HealthChecker healthChecker = new HealthChecker(servers);
        healthChecker.startHealthCheck();
        RoundRobin roundRobin = new RoundRobin(servers, healthChecker);

        // Open TCP socket
        ServerSocket socket = new ServerSocket(port);

        // Use Thread Pool
        ExecutorService threadPool = Executors.newFixedThreadPool(10);

        System.out.println("-----------");
        System.out.println("Proxy started on port " + port);
        System.out.println("Backend servers: " + servers);
        System.out.println("-----------");

        while (true) {
            // TCP Connection
            Socket connectionSocket = socket.accept();

            // Execute Thread
            threadPool.execute(() -> {
                try { handleRequest(connectionSocket, roundRobin, healthChecker); }
                catch (Exception e) { e.printStackTrace(); }
            });
        }
    }

    private static HashMap<String, String> parseArgs(String[] args) {
        if (args.length % 2 != 0)
            throw new IllegalArgumentException("Every option needs a value.");

        HashMap<String, String> arguments = new HashMap<>();

        for (int i = 0; i < args.length; i += 2)
            arguments.put(args[i], args[i + 1]);

        return arguments;
    }

    private static void handleRequest(Socket socket, RoundRobin roundRobin, HealthChecker healthChecker) {
        try (Socket connectionSocket = socket) {
            // Client Socket Input/Output
            InputStream inFromClient = connectionSocket.getInputStream();
            DataOutputStream outToClient = new DataOutputStream(connectionSocket.getOutputStream());

            try {
                // Parse client request
                Request request = Request.parseRequest(inFromClient);

                // Select backend port by round robin
                int backendPort;
                boolean isNewSession = !hasProxyCookie(request);

                if (isNewSession) {
                    backendPort = roundRobin.getNext();

                    // If no healthy servers
                    if (backendPort == -1) {
                        Response response = new Response(
                            Status.SERVICE_UNAVAILABLE, "No Healthy Backend Servers", null
                        );

                        outToClient.write(response.toMessage());
                        outToClient.flush();
                        return;
                    }
                } else {
                    // If proxy cookie exists -> sticky session
                    backendPort = getProxyCookie(request);

                    if (!healthChecker.isHealthy(backendPort)) {
                        Response response = new Response(
                            Status.INTERNAL_SERVER_ERROR, "Sticky Backend Unavailable", null
                        );

                        outToClient.write(response.toMessage());
                        outToClient.flush();
                        return;
                    }
                }

                // Update request headers for proxy
                request.getHeaders().put("host", "localhost:" + backendPort);
                request.getHeaders().put("x-forwarded-for", connectionSocket.getInetAddress().getHostAddress());

                // Connect to backend server
                try (Socket backendSocket = new Socket()) {
                    backendSocket.connect(
                        new InetSocketAddress("localhost", backendPort), 1000
                    );
                    backendSocket.setSoTimeout(5000);

                    DataOutputStream outToServer = new DataOutputStream(backendSocket.getOutputStream());
                    InputStream inFromServer = backendSocket.getInputStream();

                    // Forward request to backend
                    outToServer.write(request.toMessage());
                    outToServer.flush();

                    System.out.println("[PROXY] Backend=" + backendPort + " Method=" + request.getMethod() +
                            " Target=" + request.getUrl() + " Session=" + (isNewSession ? "New" : "Sticky"));

                    // Receive backend response
                    Response response = Response.parseResponse(inFromServer);

                    // Set Sticky Session Cookie
                    if (isNewSession) {
                        response.getHeaders().put(
                                "Set-Cookie",
                                "PROXY_ROUTE=" + backendPort + "; Path=/"
                        );
                    }

                    // Forward response to client
                    outToClient.write(response.toMessage());
                    outToClient.flush();

                } catch (IOException e) {
                    Response response = new Response(
                        isNewSession ? Status.SERVICE_UNAVAILABLE : Status.INTERNAL_SERVER_ERROR,
                        "Backend Server Unavailable",
                        null
                    );

                    outToClient.write(response.toMessage());
                    outToClient.flush();
                }
            } catch (EOFException e) {
                System.err.println(e.getMessage());
            } catch (IllegalArgumentException e) {
                Response response = new Response(Status.BAD_REQUEST, "Bad Request", null);
                outToClient.write(response.toMessage());
            } catch (Exception e) {
                e.printStackTrace();

                Response response = new Response(Status.INTERNAL_SERVER_ERROR, "Internal Server Error", null);
                outToClient.write(response.toMessage());
            }

            outToClient.flush();
        } catch (EOFException e) {
            System.err.println(e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static int getProxyCookie(Request request) {
        String cookie = request.getHeaders().getOrDefault("cookie", "");

        for (String part: cookie.split(";")) {
            String[] values = part.trim().split("=", 2);

            if (values.length == 2 && values[0].trim().equals("PROXY_ROUTE")) {
                try {
                    return Integer.parseInt(values[1].trim());
                } catch (NumberFormatException e) {
                    return -1;
                }
            }
        }

        return -1;
    }


    private static boolean hasProxyCookie(Request request) {
        String cookie = request.getHeaders().getOrDefault("cookie", "");

        for (String part: cookie.split(";")) {
            String[] values = part.trim().split("=", 2);
            if (values[0].trim().equals("PROXY_ROUTE")) return true;
        }

        return false;
    }

}
