package com.techpulse.springberg.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Data
public class PdfRequest {

    @NotNull
    private DocumentType type;

    private String content;

    private List<MultipartFile> files;
}