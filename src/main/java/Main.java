import java.awt.Desktop;
import java.io.File;
import java.io.InputStream;
import java.io.PrintStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Main {
    private static final String API_URL = "https://api.groq.com/openai/v1/chat/completions";
    private static final String MODEL   = "openai/gpt-oss-120b";
    private static final String API_KEY = loadApiKey();

    private static String loadApiKey() {
        // 1. Check system environment variables first
        String envKey = System.getenv("GROQ_API_KEY");
        if (envKey != null && !envKey.isBlank()) {
            return envKey.trim();
        }
        // 2. Otherwise read from local .env file
        try {
            Path envFile = Path.of(".env");
            if (Files.exists(envFile)) {
                for (String line : Files.readAllLines(envFile, StandardCharsets.UTF_8)) {
                    line = line.trim();
                    if (line.startsWith("GROQ_API_KEY=")) {
                        return line.substring("GROQ_API_KEY=".length()).trim();
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Warning: Could not read .env file: " + e.getMessage());
        }
        return "";
    }

    public static void main(String[] args) throws Exception {
        // Automatically switch Windows console to UTF-8 so symbols render properly
        if (System.getProperty("os.name").toLowerCase().contains("win")) {
            new ProcessBuilder("cmd", "/c", "chcp 65001 > nul").inheritIO().start().waitFor();
        }
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));

        if (API_KEY.isEmpty()) {
            System.err.println("Error: GROQ_API_KEY not found! Make sure your .env file has GROQ_API_KEY=gsk_...");
            return;
        }

        HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.ALWAYS)
                .connectTimeout(Duration.ofSeconds(30))
                .build();

        Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8);
        List<String> history = new ArrayList<>();

        System.out.println("Bob the Chat Bot");
        System.out.println("Commands: type normally to chat | type 'draw <prompt>' to generate an image | type 'bye' to exit\n");

        while (true) {
            System.out.print("User: ");
            String userInput = scanner.nextLine().trim();

            if (userInput.isEmpty()) continue;

            if (userInput.equalsIgnoreCase("bye")) {
                System.out.println("Bob AI: Bye see you later!");
                break;
            }

            if (userInput.toLowerCase().startsWith("draw ")) {
                String prompt = userInput.substring(5).trim();
                if (prompt.isEmpty()) {
                    System.out.println("Bob AI: Please tell me what to draw (e.g., draw a sunset over mountains)\n");
                } else {
                    generateImage(client, prompt);
                }
                continue;
            }

            history.add("{\"role\":\"user\",\"content\":\"" + escapeJson(userInput) + "\"}");

            try {
                // Inject live local PC date & time on every message
                String liveTime = ZonedDateTime.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy 'at' hh:mm:ss a z"));
                String systemMsg = "{\"role\":\"system\",\"content\":\"You are Bob, a helpful, friendly, and concise AI assistant. "
                        + "The user's current local date and time is " + liveTime + ". "
                        + "Reply in plain conversational text without markdown bolding, code blocks, or shell prompts unless asked.\"}";

                List<String> payloadMessages = new ArrayList<>();
                payloadMessages.add(systemMsg);
                payloadMessages.addAll(history);

                String jsonBody = "{\"model\":\"" + MODEL + "\",\"messages\":[" + String.join(",", payloadMessages) + "]}";

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(API_URL))
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + API_KEY)
                        .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                        .build();

                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

                if (response.statusCode() == 200) {
                    String reply = extractContent(response.body());
                    System.out.println("Bob AI: " + reply + "\n");
                    history.add("{\"role\":\"assistant\",\"content\":\"" + escapeJson(reply) + "\"}");
                } else {
                    System.err.println("API Error (" + response.statusCode() + "): " + response.body() + "\n");
                }
            } catch (Exception e) {
                System.err.println("Error: " + e.getMessage() + "\n");
            }
        }
        scanner.close();
    }

    private static void generateImage(HttpClient client, String prompt) {
        System.out.println("Bob AI: Generating image for \"" + prompt + "\"... (takes ~5-10 seconds)");
        try {
            String encodedPrompt = URLEncoder.encode(prompt, StandardCharsets.UTF_8).replace("+", "%20");
            String imageUrl = "https://image.pollinations.ai/prompt/" + encodedPrompt + "?nologo=true";

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(imageUrl))
                    .header("User-Agent", "Mozilla/5.0")
                    .timeout(Duration.ofSeconds(60))
                    .GET()
                    .build();

            HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());

            if (response.statusCode() == 200) {
                String fileName = "bob_img_" + System.currentTimeMillis() + ".png";
                Path outputPath = Path.of(fileName);

                try (InputStream in = response.body()) {
                    Files.copy(in, outputPath, StandardCopyOption.REPLACE_EXISTING);
                }

                System.out.println("Bob AI: Saved image as " + fileName + "\n");

                if (Desktop.isDesktopSupported()) {
                    Desktop.getDesktop().open(new File(fileName));
                }
            } else {
                System.err.println("Bob AI: Image service returned status " + response.statusCode() + "\n");
            }
        } catch (Exception e) {
            System.err.println("Bob AI: Failed to generate image - " + e.getMessage() + "\n");
        }
    }

    private static String escapeJson(String text) {
        return text.replace("\\", "\\\\")
                   .replace("\"", "\\\"")
                   .replace("\n", "\\n")
                   .replace("\r", "\\r");
    }

    private static String extractContent(String json) {
        Matcher m = Pattern.compile("\"content\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(json);
        String lastMatch = "";
        while (m.find()) {
            lastMatch = m.group(1);
        }
        StringBuilder sb = new StringBuilder();
        Matcher u = Pattern.compile("\\\\u([0-9a-fA-F]{4})").matcher(lastMatch);
        while (u.find()) {
            u.appendReplacement(sb, String.valueOf((char) Integer.parseInt(u.group(1), 16)));
        }
        u.appendTail(sb);

        return sb.toString()
                 .replace("\\n", "\n")
                 .replace("\\\"", "\"")
                 .replace("\\\\", "\\")
                 // Normalize curly quotes and special spaces to clean ASCII
                 .replace("\u2019", "'")
                 .replace("\u2018", "'")
                 .replace("\u201C", "\"")
                 .replace("\u201D", "\"")
                 .replace("\u2014", " - ")
                 .replace("\u2013", "-")
                 .replace("\u202F", " ")
                 .replace("\u00A0", " ");
    }
}