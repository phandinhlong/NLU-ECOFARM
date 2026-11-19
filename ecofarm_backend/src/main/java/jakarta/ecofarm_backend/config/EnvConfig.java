package jakarta.ecofarm_backend.config;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public class EnvConfig {
    private static final Map<String, String> ENV = new HashMap<>();

    static {
        // 1. Đọc .env mặc định đóng gói trong WAR (src/main/resources/.env)
        try (InputStream is = EnvConfig.class.getClassLoader().getResourceAsStream(".env")) {
            if (is != null) {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                    parseReader(reader);
                }
            }
        } catch (Exception e) {
            System.err.println("EnvConfig: Không đọc được .env từ classpath: " + e.getMessage());
        }

        // 2. .env trên ổ đĩa ghi đè giá trị mặc định. Nhờ vậy file .env ở project
        // root (chứa QR signing key, không commit) vẫn được dùng khi chạy dev,
        // dù WAR đã có sẵn một .env khác trong classpath.
        String[] candidatePaths = {
                "src/.env",
                ".env",
                "/home/vinh/Vinh/Coder/NLU-ECOFARM/ecofarm_backend/src/.env"
        };

        for (String path : candidatePaths) {
            File file = new File(path);
            if (file.exists() && file.isFile()) {
                try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
                    parseReader(reader);
                    break;
                } catch (Exception ignored) {
                }
            }
        }

        // 2b. Khi chạy trong WildFly, thư mục làm việc là .../bin nên không thấy
        // .env của project: chỉ định đường dẫn tuyệt đối qua ECOFARM_ENV_FILE.
        String explicitPath = System.getProperty("ECOFARM_ENV_FILE");
        if (explicitPath == null || explicitPath.isBlank()) {
            explicitPath = System.getenv("ECOFARM_ENV_FILE");
        }
        if (explicitPath != null && !explicitPath.isBlank()) {
            File explicitFile = new File(explicitPath);
            if (explicitFile.isFile()) {
                try (BufferedReader reader = new BufferedReader(new FileReader(explicitFile))) {
                    parseReader(reader);
                } catch (Exception e) {
                    System.err.println("EnvConfig: Không đọc được " + explicitPath + ": " + e.getMessage());
                }
            }
        }

        // 3. Biến môi trường hệ thống (nếu có biến nào ghi đè)
        ENV.putAll(System.getenv());

        // 4. System properties cho phép cấu hình khi chạy container/WildFly:
        //    -DQR_SIGNING_PRIVATE_KEY_B64=...
        for (String key : new String[]{
                "QR_SIGNING_KID",
                "QR_SIGNING_PRIVATE_KEY_B64",
                "QR_SIGNING_PUBLIC_KEY_B64",
                "QR_SIGNING_PUBLIC_KEYS"
        }) {
            String value = System.getProperty(key);
            if (value != null && !value.isBlank()) {
                ENV.put(key, value);
            }
        }
    }

    private static void parseReader(BufferedReader reader) throws Exception {
        String line;
        while ((line = reader.readLine()) != null) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] parts = line.split("=", 2);
            if (parts.length == 2) {
                String key = parts[0].trim();
                String value = parts[1].trim();
                // Bỏ dấu nháy kép hoặc nháy đơn nếu có
                if ((value.startsWith("\"") && value.endsWith("\"")) ||
                        (value.startsWith("'") && value.endsWith("'"))) {
                    value = value.substring(1, value.length() - 1);
                }
                ENV.put(key, value);
            }
        }
    }

    public static String getKey(String key) {
        String value = ENV.get(key);
        return value != null ? value : System.getenv(key);
    }
    public static String getKey(String key, String def) {
        String value = getKey(key);
        return value == null || value.isBlank() ? def : value;
    }

    public static int getInt(String key, int defaultValue) {
        String value = getKey(key);
        return value == null || value.isBlank() ? defaultValue : Integer.parseInt(value.trim());
    }
}