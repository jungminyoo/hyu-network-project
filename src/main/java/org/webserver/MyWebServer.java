package org.webserver;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;

public class MyWebServer {
    // Set static file path
    private static final Path rootPath = Paths.get("./docs/public").toAbsolutePath().normalize();

    public static void main(String[] args) throws Exception {
        // Parse command line arguments
        HashMap<String, String> arguments = parseArgs(args);

        // Open TCP socket (default port: 8080)
        ServerSocket socket = new ServerSocket(
                arguments.containsKey("--port") ? Integer.parseInt(arguments.get("--port")) : 8080
        );

        String line;
        while (true) {
            // TCP Connection
            Socket connectionSocket = socket.accept();

            // Socket Input/Output
            InputStream inFromClient = connectionSocket.getInputStream();
            DataOutputStream outToClient = new DataOutputStream(connectionSocket.getOutputStream());

            // Process every messages

            // Request Line Field
            line = readLine(inFromClient);
            HashMap<String, String> infos = parseRequestLine(line);

            // Headers Field
            HashMap<String, String> requestHeaders = new HashMap<>();
            while (!(line = readLine(inFromClient)).isEmpty())
                parseHeader(line, requestHeaders);

            // Body Field
            int contentLength = Integer.parseInt(requestHeaders.getOrDefault("Content-Length", "0"));
            byte[] body = readBody(inFromClient, contentLength);

            // Make request object
            Request request = new Request(infos, requestHeaders, body);
            System.out.println(request);

            // Process
            Path staticFilePath = rootPath.resolve(request.getUrl().substring(1)).normalize();
            byte[] content;
            if (Files.isRegularFile(staticFilePath))
                content = Files.readAllBytes(staticFilePath);
            else content = "Not Found".getBytes(StandardCharsets.UTF_8);

            // Make response object
            HashMap<String, String> responseHeaders = new HashMap<>();
            responseHeaders.put("Content-Type", "text/html");
            Response response = new Response("HTTP/1.1", Status.OK, responseHeaders, content);
            System.out.println(response);
            outToClient.write(response.toMessage());

            connectionSocket.close();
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

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        int b;

        while ((b = in.read()) != -1) {
            if (b == '\n') break;
            if (b != '\r') buffer.write(b);
        }

        if (b == -1 && buffer.size() == 0)
            throw new EOFException("Unexpected end of request.");

        return buffer.toString(StandardCharsets.ISO_8859_1);
    }

    private static HashMap<String, String> parseRequestLine(String requestLine) {
        HashMap<String, String> requestLineMap = new HashMap<>();

        String[] splittedRequestLine = requestLine.split(" ");

        if (splittedRequestLine.length != 3)
            throw new RuntimeException("Request line needs 3 values.");

        requestLineMap.put("method", splittedRequestLine[0]);
        requestLineMap.put("url", splittedRequestLine[1]);
        requestLineMap.put("version", splittedRequestLine[2]);

        return requestLineMap;
    }

    private static void parseHeader(String headerLine, HashMap<String, String> headers) {
        String[] splittedHeaderLine = headerLine.split(": ");

        if (splittedHeaderLine.length != 2)
            throw new RuntimeException("Header line needs only key and value.");

        headers.put(splittedHeaderLine[0], splittedHeaderLine[1]);
    }

    private static byte[] readBody(InputStream in, int contentLength) throws IOException {
        byte[] body = new byte[contentLength];
        int read = 0;

        while (read < contentLength) {
            int currentRead = in.read(body, read, contentLength - read);
            if (read == -1) throw new EOFException("Body should be long as Content-Length");
            read += currentRead;
        }

        return body;
    }
}
