package org.webserver;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.HashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MyWebServer {
    public static void main(String[] args) throws Exception {
        // Parse command line arguments
        HashMap<String, String> arguments = parseArgs(args);

        // Open TCP socket (default port: 8080)
        ServerSocket socket = new ServerSocket(
                arguments.containsKey("--port") ? Integer.parseInt(arguments.get("--port")) : 8080
        );

        // Set slow-down
        Service.setSlowDown(
                Integer.parseInt(arguments.getOrDefault("--slowDown", "0"))
        );

        // Use Thread Pool
        ExecutorService threadPool = Executors.newFixedThreadPool(10);

        while (true) {
            // TCP Connection
            Socket connectionSocket = socket.accept();

            // Execute Thread
            threadPool.execute(() -> {
                try { handleRequest(connectionSocket); }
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

    private static void handleRequest(Socket socket) {
        try (Socket connectionSocket = socket) {
            // Socket Input/Output
            InputStream inFromClient = connectionSocket.getInputStream();
            DataOutputStream outToClient = new DataOutputStream(connectionSocket.getOutputStream());

            try {
                // Parse request
                Request request = Request.parseRequest(inFromClient);
                System.out.println("[BACKEND] Port: " + connectionSocket.getLocalPort()); // PROXY DEBUG
                System.out.println(request); // REQUEST DEBUG

                // Process and send response
                Response response = Controller.routeAndProcess(request);
                System.out.println(response); // DEBUG
                outToClient.write(response.toMessage());

            } catch (EOFException e) {
                // Client disconnected or request body was incomplete
                System.err.println(e.getMessage());

            } catch (IllegalArgumentException e) {
                // Invalid HTTP request
                Response response = new Response(Status.BAD_REQUEST, "Bad Request", null);
                outToClient.write(response.toMessage());

            } catch (Exception e) {
                // Internal server error
                e.printStackTrace();

                Response response = new Response(Status.INTERNAL_SERVER_ERROR, "Internal Server Error", null);
                outToClient.write(response.toMessage());
            }

            outToClient.flush();

        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
