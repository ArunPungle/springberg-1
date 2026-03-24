package com.techpulse.springberg.controller;

import com.techpulse.springberg.service.DocumentService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/pdf")
public class DocumentController {

    @Autowired
    private DocumentService service;


    @PostMapping("/html")
    public ResponseEntity<byte[]> html(@RequestBody String html) {
        log.info("Received HTML to PDF request");
        log.debug("HTML content length: {}", html.length());
        byte[] pdf = service.htmlToPdf(html);
        log.info("HTML to PDF endpoint returning PDF of size: {} bytes", pdf.length);
        return build(pdf);
    }

    @PostMapping("/markdown")
    public ResponseEntity<byte[]> markdown(@RequestBody String md) {
        log.info("Received Markdown to PDF request");
        log.debug("Markdown content length: {}", md.length());
        byte[] pdf = service.markdownToPdf(md);
        log.info("Markdown to PDF endpoint returning PDF of size: {} bytes", pdf.length);
        return build(pdf);
    }

    @PostMapping(value = "/merge", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<byte[]> merge(@RequestParam List<MultipartFile> files) {
        log.info("Received PDF merge request with {} files", files.size());
        files.forEach(f ->
                log.debug("Merging file: {} (size: {} bytes)",
                        f.getOriginalFilename(), f.getSize()));
        byte[] pdf = service.mergePdf(files);
        log.info("PDF merge endpoint returning merged PDF of size: {} bytes", pdf.length);
        return build(pdf);
    }

    @PostMapping(value = "/office", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<byte[]> office(@RequestParam List<MultipartFile> files) {
        log.info("Received Office to PDF request with {} files", files.size());
        files.forEach(f -> log.debug("Converting file: {} (size: {} bytes)", f.getOriginalFilename(), f.getSize()));
        byte[] pdf = service.officeToPdf(files);
        log.info("Office to PDF endpoint returning PDF of size: {} bytes", pdf.length);
        return build(pdf);
    }

    private ResponseEntity<byte[]> build(byte[] pdf) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=document.pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}