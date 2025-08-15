import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Scanner;

public class ConversorMoedas {

    private static final String API_BASE = "https://v6.exchangerate-api.com/v6/";
    private static String apiKey;

    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        apiKey = System.getenv("EXCHANGE_RATE_API_KEY");

        if (apiKey == null || apiKey.isBlank()) {
            System.out.print("Informe sua API Key da ExchangeRate-API: ");
            apiKey = sc.nextLine().trim();
        }

        System.out.println("=== Conversor de Moedas ===");
        System.out.println("Escolha uma opção de conversão:");
        System.out.println("1) USD -> BRL");
        System.out.println("2) BRL -> USD");
        System.out.println("3) EUR -> BRL");
        System.out.println("4) BRL -> EUR");
        System.out.println("5) USD -> EUR");
        System.out.println("6) EUR -> USD");
        System.out.print("Opção (1-6): ");

        String opcaoStr = sc.nextLine().trim();
        int opcao;
        try {
            opcao = Integer.parseInt(opcaoStr);
        } catch (NumberFormatException e) {
            System.out.println("Opção inválida. Encerrando.");
            sc.close();
            return;
        }

        String base, target;
        switch (opcao) {
            case 1: base = "USD"; target = "BRL"; break;
            case 2: base = "BRL"; target = "USD"; break;
            case 3: base = "EUR"; target = "BRL"; break;
            case 4: base = "BRL"; target = "EUR"; break;
            case 5: base = "USD"; target = "EUR"; break;
            case 6: base = "EUR"; target = "USD"; break;
            default:
                System.out.println("Opção inválida. Encerrando.");
                sc.close();
                return;
        }

        System.out.print("Informe o valor a converter: ");
        String valorStr = sc.nextLine().trim().replace(",", ".");
        double valor;
        try {
            valor = Double.parseDouble(valorStr);
        } catch (NumberFormatException e) {
            System.out.println("Valor inválido. Encerrando.");
            sc.close();
            return;
        }

        try {
            double convertido = converter(base, target, valor);
            System.out.printf(Locale.US,
                    "Resultado: %.2f %s = %.2f %s%n",
                    valor, base, convertido, target
            );
        } catch (Exception e) {
            System.out.println("Falha ao converter: " + e.getMessage());
        } finally {
            sc.close();
        }
    }

    private static double converter(String base, String target, double amount) throws Exception {
        String url = API_BASE
                + URLEncoder.encode(apiKey, "UTF-8")
                + "/pair/"
                + base + "/" + target + "/"
                + String.format(Locale.US, "%.6f", amount);

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();

        HttpResponse<String> resp = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() != 200) {
            throw new RuntimeException("HTTP " + resp.statusCode());
        }

        String body = resp.body();

        String result = getJsonString(body, "result");
        if (result == null || !"success".equalsIgnoreCase(result)) {
            String errorType = getJsonString(body, "error-type");
            throw new RuntimeException("API retornou erro: " + (errorType != null ? errorType : "desconhecido"));
        }

        Double conversionResult = getJsonNumber(body, "conversion_result");
        if (conversionResult != null) {
            return conversionResult;
        }

        // Fallback: calcula via taxa se "conversion_result" não vier
        Double rate = getJsonNumber(body, "conversion_rate");
        if (rate == null) {
            throw new RuntimeException("Resposta inesperada da API.");
        }
        return rate * amount;
    }

    // Leitura simples de campo string em JSON (sem dependências externas)
    private static String getJsonString(String json, String key) {
        String pattern = "\"" + key + "\"";
        int idx = json.indexOf(pattern);
        if (idx < 0) return null;
        int colon = json.indexOf(":", idx + pattern.length());
        if (colon < 0) return null;
        int startQuote = json.indexOf("\"", colon + 1);
        if (startQuote < 0) return null;
        int endQuote = json.indexOf("\"", startQuote + 1);
        if (endQuote < 0) return null;
        return json.substring(startQuote + 1, endQuote);
    }

    // Leitura simples de campo numérico em JSON (sem dependências externas)
    private static Double getJsonNumber(String json, String key) {
        String pattern = "\"" + key + "\"";
        int idx = json.indexOf(pattern);
        if (idx < 0) return null;
        int colon = json.indexOf(":", idx + pattern.length());
        if (colon < 0) return null;

        int i = colon + 1;
        while (i < json.length() && Character.isWhitespace(json.charAt(i))) i++;
        int start = i;

        while (i < json.length()) {
            char c = json.charAt(i);
            if ((c >= '0' && c <= '9') || c == '.' || c == '-' || c == '+' || c == 'E' || c == 'e') {
                i++;
            } else break;
        }

        String numStr = json.substring(start, i);
        try {
            return Double.parseDouble(numStr);
        } catch (Exception e) {
            return null;
        }
    }
}