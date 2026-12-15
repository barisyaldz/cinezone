package com.justwatch.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class ReportSubmitDto {

    @NotBlank
    @Pattern(regexp = "COMMENT|VIDEO|MESSAGE", message = "Tip COMMENT, VIDEO veya MESSAGE olmalıdır")
    private String type;

    @NotNull
    private Long targetId;

    @NotBlank
    @Size(min = 10, max = 1000, message = "Mesaj 10-1000 karakter arasında olmalıdır")
    private String message;

    public String getType() { return type; }
    public Long getTargetId() { return targetId; }
    public String getMessage() { return message; }
    public void setType(String type) { this.type = type; }
    public void setTargetId(Long targetId) { this.targetId = targetId; }
    public void setMessage(String message) { this.message = message; }
}
