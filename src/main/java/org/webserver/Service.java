package org.webserver;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;

public class Service {
    // Set static file path
    private static final Path rootPath = Paths.get("./docs/public").toAbsolutePath().normalize();
    private static final Path uploadPath = Paths.get("./docs/upload").toAbsolutePath().normalize();
    private static final Object fileLock = new Object();
    private static int slowDown = 0;

    public static Response healthCheck() {
        return new Response(Status.OK, "OK", "text/plain; charset=UTF-8");
    }

    public static Response get(Request request) {
        try {
            String filename, url = request.getUrl();
            if (url.contains("filename")) {
                String[] splittedUrl = url.split("=");
                if (splittedUrl.length != 2) return new Response(Status.BAD_REQUEST, "Invalid Filename", null);
                filename = splittedUrl[1];
            }
            else filename = url.substring(1);

            Path staticFilePath = rootPath.resolve(filename).normalize();

            if (!Files.isRegularFile(staticFilePath))
                return new Response(Status.NOT_FOUND, "File Not Found", null);

            String contentType = Files.probeContentType(staticFilePath);

            if (contentType == null)
                contentType = "application/octet-stream";

            return new Response(Status.OK, Files.readAllBytes(staticFilePath), contentType);
        } catch (IOException e) {
            return new Response(Status.INTERNAL_SERVER_ERROR, "File IO Error", null);
        }
    }


    public static Response put(Request request) {
        String url = request.getUrl();

        if (!url.startsWith("/upload/") || url.length() <= 8)
            return new Response(Status.BAD_REQUEST, "Invalid Filename", null);

        String filename = url.substring(8);
        Path uploadFilePath = uploadPath.resolve(filename).normalize();

        if (!uploadFilePath.startsWith(uploadPath))
            return new Response(Status.FORBIDDEN, "Invalid File Path", null);

        if (request.getBody() == null)
            return new Response(Status.BAD_REQUEST, "Empty Request Body", null);

        return writeFile(uploadFilePath, request.getBody());
    }


    public static Response post(Request request) {
        // Check Content-Type and Boundary
        String contentType = request.getHeaders().getOrDefault("content-type", "");

        if (!contentType.toLowerCase().startsWith("multipart/form-data"))
            return new Response(Status.BAD_REQUEST, "Invalid Content-Type", null);

        String boundary = null;
        for (String part : contentType.split(";")) {
            part = part.trim();
            if (part.toLowerCase().startsWith("boundary="))
                boundary = part.substring(9).replace("\"", "");
        }

        if (boundary == null || boundary.isEmpty())
            return new Response(Status.BAD_REQUEST, "Missing Boundary", null);

        // Parse Multipart Body
        byte[] body = request.getBody();
        if (body == null)
            return new Response(Status.BAD_REQUEST, "Invalid Request Body", null);

        byte[] delimiter = ("--" + boundary).getBytes(StandardCharsets.ISO_8859_1);
        byte[] separator = "\r\n\r\n".getBytes(StandardCharsets.ISO_8859_1);
        byte[] nextDelimiter = ("\r\n--" + boundary).getBytes(StandardCharsets.ISO_8859_1);

        int position = 0;

        while (position < body.length) {
            int start = findBytes(body, delimiter, position);
            if (start == -1)
                break;

            int headerStart = start + delimiter.length;
            if (headerStart + 1 >= body.length)
                return new Response(Status.BAD_REQUEST, "Invalid Multipart Body", null);

            if (body[headerStart] == '-' && body[headerStart + 1] == '-')
                break;

            if (body[headerStart] != '\r' || body[headerStart + 1] != '\n')
                return new Response(Status.BAD_REQUEST, "Invalid Multipart Body", null);

            headerStart += 2;

            int headerEnd = findBytes(body, separator, headerStart);
            if (headerEnd == -1)
                return new Response(Status.BAD_REQUEST, "Invalid Multipart Header", null);

            String partHeaders = new String(body, headerStart,
                    headerEnd - headerStart, StandardCharsets.ISO_8859_1);

            int fileStart = headerEnd + separator.length;
            int fileEnd = findBytes(body, nextDelimiter, fileStart);

            if (fileEnd == -1)
                return new Response(Status.BAD_REQUEST, "Invalid Multipart Body", null);

            if (partHeaders.contains("name=\"file\"")) {
                // Extract Filename
                String filename = null;

                for (String headerLine : partHeaders.split("\r\n")) {
                    if (headerLine.toLowerCase().startsWith("content-disposition:")) {
                        for (String value : headerLine.split(";")) {
                            value = value.trim();
                            if (value.startsWith("filename="))
                                filename = value.substring(9).replace("\"", "");
                        }
                    }
                }

                if (filename == null || filename.isEmpty())
                    return new Response(Status.BAD_REQUEST, "Invalid Filename", null);

                // Save File
                Path uploadFilePath = uploadPath.resolve(filename).normalize();

                if (!uploadFilePath.startsWith(uploadPath) || uploadFilePath.equals(uploadPath))
                    return new Response(Status.FORBIDDEN, "Invalid File Path", null);

                byte[] fileData = Arrays.copyOfRange(body, fileStart, fileEnd);

                return writeFile(uploadFilePath, fileData);
            }

            position = fileEnd + 2;
        }

        return new Response(Status.BAD_REQUEST, "File Part Not Found", null);
    }

    public static void setSlowDown(int milliseconds) {
        if (milliseconds < 0)
            throw new IllegalArgumentException("slowDown must be 0 or positive.");

        slowDown = milliseconds;
    }


    private static Response writeFile(Path filePath, byte[] body) {
        synchronized (fileLock) {
            String threadName = Thread.currentThread().getName();
            String filename = filePath.getFileName().toString();

            System.out.println("[ENTER] " + threadName + " - " + filename);

            try {
                Files.createDirectories(filePath.getParent());

                boolean exists = Files.exists(filePath);

                if (slowDown > 0)
                    Thread.sleep(slowDown);

                Files.write(filePath, body);

                if (exists)
                    return new Response(Status.OK, "File Updated", "text/plain; charset=UTF-8");
                else
                    return new Response(Status.CREATED, "File Created", "text/plain; charset=UTF-8");

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return new Response(Status.INTERNAL_SERVER_ERROR, "Thread Interrupted", null);

            } catch (IOException e) {
                return new Response(Status.INTERNAL_SERVER_ERROR, "File IO Error", null);

            } finally {
                System.out.println("[EXIT] " + threadName + " - " + filename);
            }
        }
    }


    private static int findBytes(byte[] data, byte[] target, int start) {
        for (int i = start; i <= data.length - target.length; i++) {
            boolean matched = true;

            for (int j = 0; j < target.length; j++) {
                if (data[i + j] != target[j]) {
                    matched = false;
                    break;
                }
            }

            if (matched)
                return i;
        }

        return -1;
    }

}
