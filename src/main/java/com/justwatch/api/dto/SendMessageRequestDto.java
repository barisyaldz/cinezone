package com.justwatch.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class SendMessageRequestDto {

    @NotBlank(message = "Mesaj içeriği boş olamaz")
    @Size(max = 2000, message = "Mesaj en fazla 2000 karakter olabilir")
    private String content;

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
}
