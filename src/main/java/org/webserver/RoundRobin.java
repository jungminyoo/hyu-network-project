package org.webserver;

public class RoundRobin {
    private final int[] backendPorts;
    private int currentIndex = 0;
    private HealthChecker healthChecker;

    public RoundRobin(String servers, HealthChecker healthChecker) {
        String[] ports = servers.split(",");
        backendPorts = new int[ports.length];
        this.healthChecker = healthChecker;

        for (int i = 0; i < ports.length; i++)
            backendPorts[i] = Integer.parseInt(ports[i].trim());

        if (backendPorts.length == 0)
            throw new IllegalArgumentException("No Backend Servers");
    }

    public synchronized int getNext() {
        for (int i = 0; i < backendPorts.length; i++) {
            int index = currentIndex;
            currentIndex = (currentIndex + 1) % backendPorts.length;

            if (healthChecker.isHealthy(backendPorts[index]))
                return backendPorts[index];
        }

        return -1;
    }
}
