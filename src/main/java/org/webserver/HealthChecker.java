package org.webserver;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class HealthChecker {
    private final HashMap<String, Boolean> healthy;
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();

    public HealthChecker(String servers) {
        String[] ports = servers.split(",");
        healthy = new HashMap<>();

        for (String port: ports) healthy.put(port, false);
    }

    public void startHealthCheck() {
        // Initial check
        checkHealth();

        // Check every 5 seconds
        executor.scheduleWithFixedDelay(this::checkHealth, 5, 5, TimeUnit.SECONDS);
    }

    private void checkHealth() {
        // Not synchronized because key set will not be changed during execution
        for (String port: healthy.keySet())
            updateHealth(port, requestHealth(Integer.parseInt(port)));
    }

    private boolean requestHealth(int port) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("localhost", port), 1000);
            socket.setSoTimeout(1000);

            OutputStream outToServer = socket.getOutputStream();
            InputStream inFromServer = socket.getInputStream();

            // Send health check request
            String request = "GET /health HTTP/1.1\r\n" +
                    "Host: localhost:" + port + "\r\n" +
                    "Connection: close\r\n\r\n";

            outToServer.write(request.getBytes(StandardCharsets.ISO_8859_1));
            outToServer.flush();

            // Receive health check response
            Response response = Response.parseResponse(inFromServer);

            return response.getStatus() == Status.OK;
        } catch (Exception e) {
            return false;
        }
    }

    private synchronized void updateHealth(String port, boolean isHealthy) {
        if (healthy.get(port) != isHealthy) {
            healthy.put(port, isHealthy);
            System.out.println("[HEALTH] Backend=" + port + " Status=" + (isHealthy ? "Healthy" : "Unhealthy"));
        }
    }

    public synchronized boolean isHealthy(int port) {
        return Boolean.TRUE.equals(healthy.get(Integer.toString(port)));
    }
}
