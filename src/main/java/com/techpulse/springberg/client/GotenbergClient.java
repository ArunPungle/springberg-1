package com.techpulse.springberg.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import io.github.resilience4j.timelimiter.annotation.TimeLimiter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@Slf4j
@Component
public class GotenbergClient {

    @Autowired
    private WebClient webClient;

    @Value("${gotenberg.url}")
    private String baseUrl;

    private static final String CB = "gotenbergService";

    // HTML to PDF
    @CircuitBreaker(name = CB, fallbackMethod = "fallbackBytes")
    @Retry(name = CB)
    @TimeLimiter(name = CB)
    public CompletableFuture<byte[]> htmlToPdf(String html) {
        log.info("Converting HTML to PDF");
        return CompletableFuture.supplyAsync(() -> {
            try {
                log.debug("Sending HTML content to Gotenberg: {}", baseUrl);
                byte[] result = sendString("/forms/chromium/convert/html", html, "index.html");
                log.info("HTML to PDF conversion completed successfully");
                return result;
            } catch (Exception e) {
                log.error("Error converting HTML to PDF", e);
                throw new RuntimeException(e);
            }
        });
    }

    // MARKDOWN to PDF
    @CircuitBreaker(name = CB, fallbackMethod = "fallbackBytes")
    @Retry(name = CB)
    @TimeLimiter(name = CB)
    public CompletableFuture<byte[]> markdownToPdf(String md) {
        log.info("Converting Markdown to PDF");
        return CompletableFuture.supplyAsync(() -> {
            try {
                log.debug("Converting Markdown to HTML with CSS styling");
                String htmlWithCss = wrapMarkdownWithHtml(md);
                log.debug("Sending HTML content to Gotenberg: {}", baseUrl);
                byte[] result = sendString("/forms/chromium/convert/html", htmlWithCss, "index.html");
                log.info("Markdown to PDF conversion completed successfully");
                return result;
            } catch (Exception e) {
                log.error("Error converting Markdown to PDF", e);
                throw new RuntimeException(e);
            }
        });
    }

    // MERGE
    @CircuitBreaker(name = CB, fallbackMethod = "fallbackBytesList")
    @Retry(name = CB)
    @TimeLimiter(name = CB)
    public CompletableFuture<byte[]> mergePdf(List<MultipartFile> files) {
        log.info("Merging {} PDF files", files.size());
        return CompletableFuture.supplyAsync(() -> {
            try {
                log.debug("Sending merge request to Gotenberg: {}", baseUrl);
                byte[] result = sendFiles("/forms/pdfengines/merge", files);
                log.info("PDF merge completed successfully");
                return result;
            } catch (Exception e) {
                log.error("Error merging PDFs", e);
                throw new RuntimeException(e);
            }
        });
    }

    // OFFICE (WORD, EXCEL, PPT) to PDF
    @CircuitBreaker(name = CB, fallbackMethod = "fallbackBytesList")
    @Retry(name = CB)
    @TimeLimiter(name = CB)
    public CompletableFuture<byte[]> officeToPdf(List<MultipartFile> files) {
        log.info("Converting {} Office files to PDF", files.size());
        return CompletableFuture.supplyAsync(() -> {
            try {
                log.debug("Sending office conversion request to Gotenberg: {}", baseUrl);
                byte[] result = sendFiles("/forms/libreoffice/convert", files);
                log.info("Office to PDF conversion completed successfully");
                return result;
            } catch (Exception e) {
                log.error("Error converting Office files to PDF", e);
                throw new RuntimeException(e);
            }
        });
    }

    // INTERNAL
    private byte[] sendString(String uri, String content, String filename) {
        try {
            log.debug("Making POST request to: {}{}", baseUrl, uri);
            byte[] result = webClient.post()
                    .uri(baseUrl + uri)
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(BodyInserters.fromMultipartData("files",
                            new ByteArrayResource(content.getBytes()) {
                                @Override
                                public String getFilename() {
                                    return filename;
                                }
                            }))
                    .retrieve()
                    .bodyToMono(byte[].class)
                    .block();
            log.debug("Received {} bytes from Gotenberg", result != null ? result.length : 0);
            return result;
        } catch (Exception e) {
            log.error("Error sending string to {}{}", baseUrl, uri, e);
            throw new RuntimeException("Failed to send request to Gotenberg", e);
        }
    }

    // For multiple files (merge, office, etc.)
    private byte[] sendFiles(String uri, List<MultipartFile> files) {
        try {
            LinkedMultiValueMap<String, Object> body = new LinkedMultiValueMap<>();

            for (MultipartFile file : files) {
                try {
                    body.add("files", new ByteArrayResource(file.getBytes()) {
                        @Override
                        public String getFilename() {
                            return file.getOriginalFilename();
                        }
                    });
                    log.debug("Added file: {}", file.getOriginalFilename());

                } catch (Exception e) {
                    log.error("File read error for: {}", file.getOriginalFilename(), e);
                    throw new RuntimeException("File read error", e);
                }
            }

            log.debug("Making POST request to: {}{} with {} files", baseUrl, uri, files.size());
            byte[] result = webClient.post()
                    .uri(baseUrl + uri)
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(BodyInserters.fromMultipartData(body))
                    .retrieve()
                    .bodyToMono(byte[].class)
                    .block();
            log.debug("Received {} bytes from Gotenberg", result != null ? result.length : 0);
            return result;
        } catch (Exception e) {
            log.error("Error sending files to {}{}", baseUrl, uri, e);
            throw new RuntimeException("Failed to send files to Gotenberg", e);
        }
    }

    // Convert Markdown to HTML with professional CSS styling
    private String wrapMarkdownWithHtml(String markdown) {
        log.debug("Wrapping markdown content with HTML and CSS");
        // Simple markdown to HTML conversion with line breaks
        String html = markdown
                // Handle horizontal rules (multiple dashes/underscores)
                .replaceAll("(?m)^-{3,}$", "<hr>")
                .replaceAll("(?m)^_{3,}$", "<hr>")
                .replaceAll("(?m)^\\*{3,}$", "<hr>")
                // Handle separators as special text blocks
                .replaceAll("(?m)^ ----- $", "<div class=\"separator\">----- </div>")
                .replaceAll("(?m)^----- $", "<div class=\"separator\">-----</div>")
                // Handle headings
                .replaceAll("(?m)^### (.*?)$", "<h3>$1</h3>")
                .replaceAll("(?m)^## (.*?)$", "<h2>$1</h2>")
                .replaceAll("(?m)^# (.*?)$", "<h1>$1</h1>")
                // Handle lists
                .replaceAll("(?m)^\\* (.*?)$", "<li>$1</li>")
                .replaceAll("(?m)^- (.*?)$", "<li>$1</li>")
                .replaceAll("(?m)^\\+ (.*?)$", "<li>$1</li>")
                // Handle inline formatting
                .replaceAll("\\*\\*(.*?)\\*\\*", "<strong>$1</strong>")
                .replaceAll("__(.*?)__", "<strong>$1</strong>")
                .replaceAll("\\*(.*?)\\*", "<em>$1</em>")
                .replaceAll("_(.*?)_", "<em>$1</em>")
                // Handle code blocks (backticks)
                .replaceAll("`{1,}([^`]+)`{1,}", "<code>$1</code>")
                // Handle paragraphs
                .replaceAll("\n\n", "</p><p>")
                .replaceAll("\n", "<br>");
        
        log.debug("Markdown to HTML conversion completed with separator support");
        
        return "<!DOCTYPE html>\n" +
                "<html>\n" +
                "<head>\n" +
                "    <meta charset=\"UTF-8\">\n" +
                "    <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n" +
                "    <title>Document</title>\n" +
                "    <style>\n" +
                "        * {\n" +
                "            margin: 0;\n" +
                "            padding: 0;\n" +
                "            box-sizing: border-box;\n" +
                "        }\n" +
                "        body {\n" +
                "            font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif;\n" +
                "            line-height: 1.6;\n" +
                "            color: #333;\n" +
                "            background-color: #f5f5f5;\n" +
                "            padding: 40px;\n" +
                "        }\n" +
                "        h1, h2, h3, h4, h5, h6 {\n" +
                "            margin-top: 24px;\n" +
                "            margin-bottom: 12px;\n" +
                "            font-weight: 600;\n" +
                "            color: #222;\n" +
                "        }\n" +
                "        h1 {\n" +
                "            font-size: 28px;\n" +
                "            border-bottom: 3px solid #007bff;\n" +
                "            padding-bottom: 10px;\n" +
                "        }\n" +
                "        h2 {\n" +
                "            font-size: 24px;\n" +
                "            border-bottom: 2px solid #e9ecef;\n" +
                "            padding-bottom: 8px;\n" +
                "        }\n" +
                "        h3 {\n" +
                "            font-size: 20px;\n" +
                "        }\n" +
                "        p {\n" +
                "            margin-bottom: 16px;\n" +
                "            text-align: justify;\n" +
                "        }\n" +
                "        ul, ol {\n" +
                "            margin-left: 24px;\n" +
                "            margin-bottom: 16px;\n" +
                "        }\n" +
                "        li {\n" +
                "            margin-bottom: 8px;\n" +
                "        }\n" +
                "        strong {\n" +
                "            font-weight: 600;\n" +
                "            color: #007bff;\n" +
                "        }\n" +
                "        em {\n" +
                "            font-style: italic;\n" +
                "            color: #6c757d;\n" +
                "        }\n" +
                "        code {\n" +
                "            background-color: #f4f4f4;\n" +
                "            padding: 2px 6px;\n" +
                "            border-radius: 3px;\n" +
                "            font-family: 'Courier New', monospace;\n" +
                "            font-size: 14px;\n" +
                "        }\n" +
                "        blockquote {\n" +
                "            border-left: 4px solid #007bff;\n" +
                "            padding-left: 16px;\n" +
                "            margin: 16px 0;\n" +
                "            color: #666;\n" +
                "            font-style: italic;\n" +
                "        }\n" +
                "        hr {\n" +
                "            border: none;\n" +
                "            height: 2px;\n" +
                "            background: linear-gradient(to right, #ddd, #fff);\n" +
                "            margin: 32px 0;\n" +
                "        }\n" +
                "        table {\n" +
                "            width: 100%;\n" +
                "            border-collapse: collapse;\n" +
                "            margin-bottom: 16px;\n" +
                "        }\n" +
                "        table td, table th {\n" +
                "            border: 1px solid #ddd;\n" +
                "            padding: 12px;\n" +
                "            text-align: left;\n" +
                "        }\n" +
                "        table th {\n" +
                "            background-color: #f8f9fa;\n" +
                "            font-weight: 600;\n" +
                "        }\n" +
                "        a {\n" +
                "            color: #007bff;\n" +
                "            text-decoration: none;\n" +
                "        }\n" +
                "        a:hover {\n" +
                "            text-decoration: underline;\n" +
                "        }\n" +
                "    </style>\n" +
                "</head>\n" +
                "<body>\n" +
                "    <p>" + html + "</p>\n" +
                "</body>\n" +
                "</html>";
    }

    // FALLBACK METHODS
    private CompletableFuture<byte[]> fallbackBytes(String input, Throwable ex) {
        log.error("Fallback triggered for string conversion: {}", ex.getMessage());
        throw new RuntimeException("Gotenberg unavailable: " + ex.getMessage());
    }

    // For list-based methods (merge, office)
    private CompletableFuture<byte[]> fallbackBytesList(List<MultipartFile> files, Throwable ex) {
        log.error("Fallback triggered for file conversion: {}", ex.getMessage());
        throw new RuntimeException("Gotenberg unavailable: " + ex.getMessage());
    }
}