package org.webserver;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class ServerUtils {
    public static String readLine(InputStream in) throws IOException {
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
}
