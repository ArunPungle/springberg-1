package com.techpulse.springberg.service;

import com.techpulse.springberg.client.GotenbergClient;
import com.techpulse.springberg.exception.DocumentException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@Service
public class DocumentService {

    @Autowired
    private GotenbergClient client;


    public byte[] htmlToPdf(String html) {
        log.info("Processing HTML to PDF conversion request");
        if (html == null || html.isBlank()) {
            log.warn("HTML content is empty");
            throw new DocumentException("HTML cannot be empty");
        }
        try {
            log.debug("Calling GotenbergClient.htmlToPdf");
            byte[] result = client.htmlToPdf(html).join();
            log.info("Successfully converted HTML to PDF, size: {} bytes", result.length);
            return result;
        } catch (Exception e) {
            log.error("Error converting HTML to PDF", e);
            throw new DocumentException("Failed to convert HTML to PDF: " + e.getMessage());
        }
    }

    public byte[] markdownToPdf(String md) {
        log.info("Processing Markdown to PDF conversion request");
        if (md == null || md.isBlank()) {
            log.warn("Markdown content is empty");
            throw new DocumentException("Markdown cannot be empty");
        }
        try {
            log.debug("Calling GotenbergClient.markdownToPdf with markdown content length: {}", md.length());
            byte[] result = client.markdownToPdf(md).join();
            log.info("Successfully converted Markdown to PDF, size: {} bytes", result.length);
            return result;
        } catch (Exception e) {
            log.error("Error converting Markdown to PDF", e);
            throw new DocumentException("Failed to convert Markdown to PDF: " + e.getMessage());
        }
    }

    public byte[] mergePdf(List<MultipartFile> files) {
        log.info("Processing PDF merge request with {} files", files != null ? files.size() : 0);
        validate(files);
        try {
            log.debug("Calling GotenbergClient.mergePdf");
            byte[] result = client.mergePdf(files).join();
            log.info("Successfully merged {} PDFs, size: {} bytes", files.size(), result.length);
            return result;
        } catch (Exception e) {
            log.error("Error merging PDFs", e);
            throw new DocumentException("Failed to merge PDFs: " + e.getMessage());
        }
    }

    public byte[] officeToPdf(List<MultipartFile> files) {
        log.info("Processing Office to PDF conversion request with {} files", files != null ? files.size() : 0);
        validate(files);
        try {
            log.debug("Calling GotenbergClient.officeToPdf");
            byte[] result = client.officeToPdf(files).join();
            log.info("Successfully converted {} Office files to PDF, size: {} bytes", files.size(), result.length);
            return result;
        } catch (Exception e) {
            log.error("Error converting Office files to PDF", e);
            throw new DocumentException("Failed to convert Office files to PDF: " + e.getMessage());
        }
    }

    private void validate(List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            log.warn("Files list is empty or null");
            throw new DocumentException("Files required");
        }
        log.debug("Files validation passed, {} files found", files.size());
    }
}