package com.saas.crm.dto.tema;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImagenUploadResponse {
    private String url;
    private String fileName;
    private long size;
    private String contentType;
}

