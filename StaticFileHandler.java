import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

public class StaticFileHandler implements HttpHandler {
    static final String FRONTEND_DIR = "../frontend";

    public void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        if (path.equals("/")) path = "/index.html";

        File file = new File(FRONTEND_DIR, path);
        if (!file.exists() || file.isDirectory()) {
            Util.sendBytes(exchange, 404, "404 Not Found".getBytes(), "text/plain");
            return;
        }

        byte[] bytes = Files.readAllBytes(file.toPath());
        Util.sendBytes(exchange, 200, bytes, Util.contentTypeFor(path));
    }
}
